package com.stressml.util;
import com.stressml.FxTestSupport;
import com.stressml.baseline.BaselineEngine;
import com.stressml.config.AppConfig;
import com.stressml.db.DatabaseManager;
import com.stressml.demo.SyntheticDataGenerator;
import com.stressml.feature.FeatureAggregator;
import com.stressml.ml.MlClient;
import com.stressml.model.*;
import com.stressml.monitor.MonitoringService;
import com.stressml.recommendation.RecommendationEngine;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named="javafx.ui.tests", matches="true")
class AppContextTest {
    AppContext ctx; FakeMl client; DatabaseManager db;
    final Map<String,String> previous = new HashMap<>();
    void property(String key, String value) { previous.put(key, System.getProperty(key)); System.setProperty(key,value); }
    static class FakeMonitor extends MonitoringService {
        boolean active;
        FakeMonitor(FeatureAggregator a, AppConfig c) { super(a,c); }
        @Override public synchronized void start() { active=true; }
        @Override public synchronized void stop() { active=false; }
        @Override public boolean isActive() { return active; }
    }
    static class FakeMl extends MlClient {
        CountDownLatch requested = new CountDownLatch(1), release = new CountDownLatch(0), finished = new CountDownLatch(1);
        AtomicInteger calls = new AtomicInteger();
        FakeMl(AppConfig c) { super(c); }
        @Override public Optional<Prediction> predict(FeatureWindow w, List<Double> scores, boolean demo) {
            calls.incrementAndGet(); requested.countDown();
            try { release.await(4, TimeUnit.SECONDS); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            Prediction p = new Prediction(); p.featureId=w.id; p.stressScore=3.2;
            p.modelName="IsolatedTest"; p.stressLabel="Test fixture";
            finished.countDown(); return Optional.of(p);
        }
    }
    @BeforeEach void setup() throws Exception {
        property("db.url","jdbc:h2:mem:lifecycle_"+UUID.randomUUID()+";MODE=MySQL;DATABASE_TO_LOWER=TRUE");
        property("monitor.window.seconds","1"); property("app.mode","real");
        property("app.participant.code","ISOLATED");
        var config=AppConfig.load(); db=new DatabaseManager(config); db.initialiseSchemaIfEmbedded();
        var agg=new FeatureAggregator(1,20); client=new FakeMl(config);
        FxTestSupport.run(() -> ctx=new AppContext(config,db,client,new BaselineEngine(30),
                new RecommendationEngine(),agg,new FakeMonitor(agg,config),new SyntheticDataGenerator(1)));
    }
    long count(String table) throws Exception {
        try(var c=db.connection();var st=c.createStatement();var r=st.executeQuery("SELECT COUNT(*) FROM "+table)) {r.next();return r.getLong(1);}
    }
    @AfterEach void cleanup() throws Exception {
        client.release.countDown();
        FxTestSupport.run(ctx::shutdown);
        previous.forEach((k,v)->{if(v==null)System.clearProperty(k);else System.setProperty(k,v);});
    }
    @Test void sessionNavigationRetainsOneTraceAndClearsItAfterDeletion() throws Exception {
        property("app.mode", "demo");
        var cfg = AppConfig.load();
        var aggregator = new FeatureAggregator(60, 20);
        var desktop = new AppContext(cfg, db, new MlClient(cfg), new BaselineEngine(30),
                new RecommendationEngine(), aggregator, new FakeMonitor(aggregator, cfg), new SyntheticDataGenerator(60));
        FxTestSupport.run(desktop::startSession);
        try {
            var scene = new javafx.scene.Scene[1];
            FxTestSupport.run(() -> {
                scene[0] = new javafx.scene.Scene(new com.stressml.ui.MainLayout(desktop), 1000, 650);
                scene[0].getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
            });
            assertTrue(desktop.sessionId() > 0);
            String snapshot = System.getProperty("demo.snapshot");
            var completed = new CountDownLatch(snapshot == null ? 1 : 7);
            FxTestSupport.run(() -> desktop.sessionWindows.addListener(
                    (javafx.collections.ListChangeListener<FeatureWindow>) change -> completed.countDown()));
            assertTrue(completed.await(snapshot == null ? 10 : 35, TimeUnit.SECONDS));
            assertTrue(count("behavior_features") > 0);
            FxTestSupport.run(() -> {
                var root = scene[0].getRoot();
                root.applyCss();
                root.layout();
                var chart = root.lookup(".chart");
                assertNotNull(chart);
                var buttons = root.lookupAll(".button").stream().filter(javafx.scene.control.Button.class::isInstance)
                        .map(javafx.scene.control.Button.class::cast).toList();
                for (String page : List.of("Behaviour", "Explanation", "History", "Reports", "Settings", "Session")) {
                    buttons.stream().filter(b -> b.getText().equals(page)).findFirst().orElseThrow().fire();
                    root.applyCss();
                    root.layout();
                }
                assertSame(chart, root.lookup(".chart"));
                assertEquals(desktop.sessionWindows.size(),
                        ((javafx.scene.chart.LineChart<?, ?>) chart).getData().get(0).getData().size());
                if (snapshot != null) {
                    var image = scene[0].snapshot(null);
                    int width = (int) image.getWidth(), height = (int) image.getHeight();
                    var png = new java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_RGB);
                    int[] pixels = new int[width * height];
                    image.getPixelReader().getPixels(0, 0, width, height,
                            javafx.scene.image.PixelFormat.getIntArgbInstance(), pixels, 0, width);
                    png.setRGB(0, 0, width, height, pixels, 0, width);
                    try {
                        javax.imageio.ImageIO.write(png, "png", new java.io.File(snapshot));
                    } catch (java.io.IOException e) {
                        throw new java.io.UncheckedIOException(e);
                    }
                }
                assertTrue(desktop.submitSelfReport(1));
                if (Boolean.getBoolean("stressml.integration")) {
                    assertTrue(desktop.mlOnline.get(), desktop.predictionStatus.get());
                }
                desktop.recordBreak();
                assertEquals(1, desktop.sessionBreaks.get());
                desktop.deleteAllData();
            });
            FxTestSupport.run(() -> {
                assertTrue(desktop.sessionWindows.isEmpty());
                assertEquals(0, desktop.sessionBreaks.get());
            });
        } finally {
            FxTestSupport.run(desktop::shutdown);
        }
    }

    @Test void pauseResumeWaitsForACompleteNewInterval() throws Exception {
        FxTestSupport.run(ctx::startSession); FxTestSupport.run(()->ctx.setMonitoring(false));
        Thread.sleep(1100);
        assertEquals(0,count("behavior_features"));
        FxTestSupport.run(()->ctx.setMonitoring(true));
        ctx.aggregator.keyboardStats().onKeyPress(System.currentTimeMillis(),false,true,false,false,false);
        Thread.sleep(150);
        assertEquals(0,count("behavior_features"));
        assertTrue(client.requested.await(3,TimeUnit.SECONDS));
        assertEquals(1,client.calls.get());
    }
    @Test void deletionDoesNotWaitForHttpOrAllowAnOldResponseToRecreateData() throws Exception {
        client.release=new CountDownLatch(1);
        FxTestSupport.run(ctx::startSession);
        ctx.aggregator.keyboardStats().onKeyPress(System.currentTimeMillis(),false,true,false,false,false);
        assertTrue(client.requested.await(3,TimeUnit.SECONDS));
        long before=System.nanoTime(); FxTestSupport.run(ctx::deleteAllData);
        assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-before)<1000);
        assertEquals(0,count("users")); assertEquals(0,count("behavior_features"));
        client.release.countDown(); assertTrue(client.finished.await(2,TimeUnit.SECONDS)); Thread.sleep(100);
        assertEquals(0,count("predictions")); assertEquals(0,count("swell_prediction_inputs"));
        assertFalse(ctx.monitoringActive.get());
    }
    @Test void emptyIntervalStoresMeasurementsButInventsNoPrediction() throws Exception {
        FxTestSupport.run(ctx::startSession);
        Thread.sleep(1250); FxTestSupport.run(()->{});
        assertEquals(1,count("behavior_features")); assertEquals(0,count("predictions"));
        assertEquals(0,client.calls.get());
        assertTrue(Double.isNaN(ctx.latestPrediction.get().stressScore));
        assertEquals("No interaction in completed window",ctx.predictionStatus.get());
    }
}
