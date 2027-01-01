# Setup and operations

Follow the [project README](../README.md) from the directory containing `java-app/pom.xml` and `ml/requirements-lock.txt`. Use Java 17, Python 3.10 x64, Maven 3.9+ and a Windows desktop for the UI checks. Maven resolves JavaFX and JDBC dependencies. The Python lock covers the experiment scripts and the API.

## Desktop settings

The classpath defaults are in `java-app/src/main/resources/application.properties`. Java reads an optional `application.properties` from the working directory, then environment overrides and JVM properties. The launch script uses `java-app` as the working directory. A sample local override follows.

```properties
app.mode=demo
app.participant.code=Study07
app.tray.enabled=false
ml.base.url=http://127.0.0.1:8000
monitor.window.seconds=60
```

The demo uses three-second scheduling and generates synthetic measurements. The user code separates participant storage. A desktop self-report is an ordinal choice. The training target is a SWELL questionnaire score. The CSV export includes the data source and the original measurement columns.

## Operating checks

- With an external licensed workbook, run preprocessing, training and experiments from the root. Supply the CSV and its adjacent preprocessing audit together if using a custom data directory. Set `MODEL_DIR` to the full path of a custom artifact directory before starting the backend.
- Check `GET /health` for `status=ok`, `model_loaded=true`, schema 3 and 15 feature names. Check `/docs` for the request schema. A degraded server returns 503 on prediction. Restart after restoring or retraining the paired metadata and joblib files.
- For the full suite, run the server first. If port 8000 is busy, use `.\scripts\run-backend.ps1 -Port 8010` and set `$env:ML_BASE_URL='http://127.0.0.1:8010'` in the desktop terminal.
- If a Windows socket path is too long, use `.\scripts\run-java.ps1 -Demo -Packaged -SocketDirectory C:\work\sockets` with a short writable directory. On an H2 file lock, quit the other app instance via Settings or the tray.
- To regenerate the image from demo data, run the full suite with `"-Ddemo.snapshot=../docs/session-demo.png"`. The JavaFX test saves its own scene after seven synthetic observations. The regular test run captures no screenshot.
- Use **Settings → Quit & Exit Application** to exit completely. **Delete participant records** removes the selected local participant's database rows. Exported files and backups have independent lifecycles.
