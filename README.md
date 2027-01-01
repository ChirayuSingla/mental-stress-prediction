# Mental stress prediction with SWELL-KW

How much can keyboard, mouse and application activity tell us about a person's stress questionnaire rating? This Windows research application collects interaction summaries with consent, records voluntary self-reports and compares offline regression models on SWELL-KW.

**The SWELL model returns a population reference of 3.30 out of 10.** All five participant-held-out folds selected the training mean. Changes in the chart reflect measured activity. The Low, Moderate and High buttons save the user’s own rating. Individual prediction from these desktop measurements still needs external validation.

![JavaFX session with seven synthetic windows and a population reference](docs/session-demo.png)

The screenshot comes from the JavaFX demo using synthetic desktop inputs, the fitted SWELL reference and an in-memory database. The demo advances a simulated minute every three seconds. Session time uses wall time.

[Start the demo](#run-a-demonstration) · [Train and run the service](#reproduce-the-model) · [Results](#what-the-evaluation-measures) · [Engineering review](docs/engineering-review.md)

## Run a demonstration

Use Windows x64, JDK 17 and Maven 3.9+ on PATH. Verify the JDK with `java -version` and `mvn -version`. JavaFX 21 comes from Maven. Start PowerShell in the directory containing `java-app`, `ml` and `scripts`.

```powershell
mvn -f java-app/pom.xml package
.\scripts\run-java.ps1 -Demo -Packaged
```

Demo mode uses a separate synthetic session and bypasses native input hooks. The desktop can save measurements and self-reports while the service is offline. A model result requires a running backend with trained artifacts. For a disposable demo, set the following in the launching PowerShell session before running the script.

```powershell
$env:DB_URL = 'jdbc:h2:mem:demo;MODE=MySQL;DATABASE_TO_LOWER=TRUE'
```

Try **Session → Pause → Resume**, save a self-report, record a break and choose **Reports → Last 7 days**. The report counts sessions by local start date through today. Sessions spanning midnight belong to their start date. Settings offers Delete participant records and Quit. Closing the window can hide it to the tray while monitoring continues.

## Reproduce the model

Use Python 3.10 x64 and a locally licensed SWELL-KW interaction workbook with the `SWELLdata` sheet. The fitted pipeline and participant files stay local. The pinned environment includes workbook, research and test packages.

```powershell
python -m venv ml/.venv
$py = '.\ml\.venv\Scripts\python.exe'
& $py -m pip install -r ml/requirements-lock.txt
& $py -m pip check
& $py ml/preprocessing/preprocess_swell.py --input 'D:\datasets\SWELL\Behavioral-features - per minute.xlsx'
& $py ml/training/train.py
& $py ml/evaluation/run_experiments.py
.\scripts\run-backend.ps1
```

Replace the example path with the workbook location. The default input is `ml/data/raw/Behavioral-features - per minute.xlsx`. Training writes a fitted scikit-learn pipeline and schema-3 metadata into `ml/models`. Restart the server after training. Only load locally trusted joblib files. The checksum in the accompanying metadata detects accidental changes when the metadata is trusted.

In another terminal, check readiness and run the desktop. A ready service reports `model_loaded=true` and an ordered list of 15 features. Missing or inconsistent artifacts give degraded health and HTTP 503 on inference. Invalid input gives HTTP 422.

```powershell
$health = Invoke-RestMethod http://127.0.0.1:8000/health
$health | Select-Object status,model_loaded,model,prediction_kind,features_count
.\scripts\run-java.ps1 -Demo -Packaged
```

To collect your own measurements, start a new PowerShell session, set a pseudonym and launch the desktop. Consent precedes live collection. The default measurement interval is 60 seconds.

```powershell
$env:APP_PARTICIPANT_CODE = 'Study07'
.\scripts\run-java.ps1 -Packaged
```

The live collector waits for a complete nonempty window. If the model is unavailable, the application stores the measurements, displays the service status and retries on the next eligible window.

## Architecture

```mermaid
flowchart LR
    W[Local SWELL workbook] --> P[Block aggregation and audit]
    P --> N[Nested grouped evaluation]
    N --> R[Full development refit]
    R --> M[Pipeline and metadata]
    M --> API[FastAPI on loopback]
    Consent[Consent] --> Hooks[Native event aggregation]
    Hooks --> Window[Completed window]
    Demo[Synthetic generator] --> Window
    Window --> DB[(H2)]
    Window --> Mean[Session feature means]
    Mean -->|15 features| API
    API -->|Regression result and kind| Java[Java client]
    Java --> DB
    DB --> UI[JavaFX history and reports]
    Window --> Session[Session chart]
    Java --> Session
```

JavaFX and JNativeHook keep consent, pause controls and aggregate capture in one desktop process. H2 stores measurements, self-reports and the exact inputs used for inference. Python owns the feature order, fold-local transforms and estimator. A local HTTP boundary lets Java record completed windows through a service outage. Partial windows are discarded on pause. A generation counter prevents a stale HTTP response from restoring deleted or paused-session results.

The desktop submits the running mean of completed windows. Empty windows contribute to this mean and skip inference. The Explanation page compares measurements with a local personal baseline. That comparison is descriptive. Questionnaire ratings, local calibration and three-level self-reports use separate representations. See the [architecture](docs/architecture.md) and [privacy notes](docs/ethics_privacy.md).

## Desktop and API contract

The deployment feature order contains 15 finite nonnegative numeric measurements:

- Keyboard: SnKeyStrokes, SnChars, SnSpecialKeys, SnDirectionKeys, SnErrorKeys, SnShortcutKeys, SnSpaces, CharactersRatio, ErrorKeyRatio.
- Mouse: SnLeftClicked, SnRightClicked, SnDoubleClicked, SnWheel, SnDragged.
- Application: SnAppChange.

The Java client submits only those 15 measurements, the demo flag and up to ten filtered session means. The service checks the exact field names and applies the fitted column order. Counts are rates per minute. Character and correction ratios are averaged per window. A correction ratio can exceed one. The character ratio ranges from zero to one. Consult [feature definitions](ml/preprocessing/features.py) for all names and the three desktop exclusions.

The returned `prediction_kind` controls the model label. A population reference has no factor attributions and bypasses score alerts. `stress_class=-1` and an empty probability map preserve the regression contract. Use Pause or Resume in the session header to control monitoring. A service outage leaves the completed measurements accessible.

## Example request

From the project root, with the model loaded, send a synthetic measurement using the service's field names. The trained mean returns the same reference for any valid input.

```powershell
$columns = (Invoke-RestMethod http://127.0.0.1:8000/health).feature_columns
$features = @{}
foreach ($name in $columns) { $features[$name] = 0.0 }
$features.SnKeyStrokes = 120.0
$features.SnChars = 90.0
$features.CharactersRatio = 0.75
$body = @{features = $features; demo_mode = $true} | ConvertTo-Json
Invoke-RestMethod http://127.0.0.1:8000/predict -Method Post -ContentType 'application/json' -Body $body |
    Select-Object model_name,prediction_kind,stress_score,demo_mode,top_factors
```

```json
{"model_name":"DummyMean","prediction_kind":"reference_baseline","stress_score":3.3,"demo_mode":true,"top_factors":[]}
```

## What the evaluation measures

The workbook contains 3,139 minute rows from 25 participants. Removing 451 relaxation rows leaves 2,688 labeled minutes. Each questionnaire response repeats within its participant, block and condition. Averaging observed minutes produces **75 labeled observations**, three per participant. Thirty-one task minutes have missing counters. Ratios with missing source counts are set missing before grouping. Fold-local imputation handles residual missing values. The preprocessing audit records source and processed hashes. Training and experiments verify the same CSV bytes.

The deployment procedure uses 15 desktop-compatible measurements. Four inner participant folds rank candidates by held-out mean absolute error. A one-standard-error rule prefers the mean, then the median, when eligible. Five outer folds estimate performance for unseen participants. All conditions from a participant remain together. The final pipeline refits on all 75 observations after evaluation.

| Held-out procedure | MAE | RMSE | R² |
|---|---:|---:|---:|
| Nested selection | 1.8772 | 2.2850 | −0.0539 |
| Training mean | 1.8772 | 2.2850 | −0.0539 |
| Training median | 1.8693 | 2.3811 | −0.1443 |
| Previous random forest | 2.1123 | 2.5614 | −0.3242 |

The median had slightly lower pooled MAE. The predefined selection rule chose the mean in each outer fold. Negative R² means the held-out squared error exceeded the error of a single constant set to the pooled evaluation mean. The desktop collector and SWELL laboratory conditions also differ. Clinical interpretation and personal alerts require separate evidence. Activity indices are unvalidated heuristics.

The scatter plot and prediction CSV now evaluate the same nested procedure. Exploratory regressors, mouse-distance comparisons and forest attributions answer separate research questions. Reproduce the numbers from `ml/results/nested_metrics.csv`, `nested_evaluation.json` and `selected_oof_predictions.csv`. Keep participant-level outputs private. [Experimental protocol](docs/experiments.md)

## Consent, storage and exports

The default H2 database is `java-app/data/stressdb`. The prediction service defaults to loopback. Pause discards the unfinished interval, and Resume starts a new full interval. Settings can delete the current participant and associated rows. Quit closes the local database. CSV copies must be removed separately. The CSV export carries the source, synthetic flag and ordinal self-report. Use that export for local inspection. Only the licensed questionnaire observations enter the SWELL training path. [Consent and data lifecycle](docs/ethics_privacy.md)

## Verification

The Windows verification run passed all 27 Python tests and all 29 Java tests, including the JavaFX navigation and HTTP checks. The Python suite also runs from a fresh source copy with 24 passing tests and three data-dependent skips. A second training run reproduced the held-out CSV byte for byte.

```powershell
.\ml\.venv\Scripts\python.exe -m pytest ml/tests -q
mvn -f java-app/pom.xml test
mvn -f java-app/pom.xml "-Djavafx.ui.tests=true" "-Dstressml.integration=true" package
```

The full Java suite needs an interactive desktop, the preprocessed CSV and the backend. It uses in-memory H2, a consent-decline workflow and a synthetic session. For a custom service port set `ML_BASE_URL` in the Java terminal. The Python suite includes isolated fitted fixtures and leakage checks. Three data checks skip when processed observations are absent. See [setup and troubleshooting](docs/setup.md) and the [engineering audit](docs/engineering-review.md).

The [previous validation report](VALIDATION_REPORT.md) and [earlier audit](AUDIT_REPORT.md) preserve earlier runs and debugging history.

## Scope and next experiments

The next study needs a separately consented desktop cohort with time-aligned questionnaire labels. Compare the frozen selection procedure with participant-specific references on future sessions. Quantify uncertainty across participants and check whether desktop counter definitions transfer before enabling individualized interpretation.

Licensed input, trained artifacts, session databases and exports belong outside source control. Two earlier commits contain database history. Review that history before distributing a clone. The source code uses the [MIT license](LICENSE). Data access follows the SWELL agreement. The paper drafts, viva material and earlier validation reports document prior research stages.

Cite Koldijk, Sappelli, Verberne, Neerincx and Kraaij (2014), “The SWELL Knowledge Work Dataset for Stress and User Modeling Research”, ACM ICMI: [author's paper](https://cs.ru.nl/~skoldijk/Papers/ICMI%202014%20paper_final_cr.pdf), [DOI](https://doi.org/10.1145/2663204.2663257). The workbook's Features and interest / Notes on the data sheets define the interaction counters and repeated condition ratings.
