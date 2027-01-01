# Engineering audit and verification

## Findings before implementation

| Severity | Evidence and consequence |
|---|---|
| Critical | Earlier Git commits include an H2 database. The current index excludes the database, but publishing full history could disclose session data. Publication needs a separate history review. |
| High | The dashboard and history plotted a constant training reference as a personal score. A missing response kind defaulted to behavioral inference. The earlier scatter also used the best exploratory regressor while deployment selected a baseline. |
| High | The experiment runner read an unchecked CSV independently of training. A changed file could produce incompatible evidence. The session and window self-report writes could commit separately. |
| Medium | Daily and weekly reports used fixed recent-session limits. Weekly output could include older sessions. Repeated navigation created live listeners and an unbounded repeating timer. |
| Cosmetic | Dark gradients, competing score cards, empty charts and small status copy obscured consent state and measurement provenance. The workspace entry guide described an older classification pipeline. |

## Priorities and implementation trade-offs

1. **Carry the estimator identity from training to the session.** Validate the fitted reference strategy, metadata and desktop feature order. Reject incompatible HTTP results before storing them. Show the training-group mean separately from individual history. A failed request leaves the current window without a saved estimate. This is intentional fail-closed behavior.
2. **Tie every experiment to its inputs.** Both entry points now parse the exact bytes checked against the preprocessing record, reuse the same grouped scoring routine and honor the same seed and folds. The scatter uses nested held-out predictions. The fixed desktop candidate table answers a separate comparison question. A changed CSV now requires another preprocessing run. The digest detects accidental mismatch and relies on a trusted local audit.
3. **Preserve a coherent session record.** Save the ordinal report and its optional window in one JDBC transaction. A stale window rolls the session update back. Save each break immediately. Use calendar ranges, partition demo and live rows, and include sessions with missing model results. This adds a write per break and a grouped range query per report. H2 indexes support those accesses at a storage cost.
4. **Keep personal metadata local where feasible.** The Java client sends the feature map, filtered score history and demo flag. It omits the participant code and active category. An inactive external rephrasing client and unused dependencies were removed. A private deployment still requires control of both processes, database access and exports. The consent text now covers tray behavior and the service boundary. Foreground-process lookup uses a bounded wait on systems that require a helper process. A timeout yields an unknown application category.
5. **Make the live view match the measured data.** Session and behaviour views append bounded chart points, keep live views across navigation, and clear on deletion. The dashboard shows activity rates and the separate self-report controls, with no constantly running dashboard clock. Session time updates on a completed window. History still loads a snapshot when opened. Long-running sessions retain the window list in memory. Reports and CSV export still perform synchronous reads.

## Reproduction evidence

Two isolated result directories yielded identical held-out prediction CSV hashes. A separate check verified disjoint participant sets, 60 training blocks and 15 test blocks per fold, and compared all 75 held-out predictions with the corresponding training mean. The final refit returned 3.30 with zero factors for the synthetic request. Check [experiments](experiments.md) for pooled metrics and interpretation.

| Check | Observed outcome |
|---|---|
| Fresh Python virtual environment, pinned dependencies and pip check | Installation passed. Dependency check passed |
| Python suite with local processed data | 27 passed. Two deprecation warnings from the HTTP testing stack |
| Python source copy without licensed data or model artifacts | 24 passed, 3 dataset-dependent checks skipped |
| Workbook processing, training, exploratory analysis | Completed, including grouped ablations, permutation importance, SHAP and condition summaries |
| FastAPI with a fitted pipeline and a missing artifact directory | Ready and degraded states verified. Valid synthetic POST returned 200, missing measurements returned 422 and missing model returned 503 |
| Java package with UI and HTTP tests | 29 passed, zero skipped. In-memory H2, isolated loopback server and synthetic UI windows |
| Java source-only build | A clean copy of the POM and src tree built offline using cached Maven dependencies. 27 tests passed and the two live-service tests were disabled |
| Desktop navigation | Session, Behaviour, Explanation, History, Reports and Settings exercised. Same live chart instance after returning. Self-report, break recording and deletion verified in memory |

The licensed workbook, model binaries and participant-level predictions are kept outside tracked files. Java verification used the local Maven dependency cache. The test suite exercises consent refusal, simulated monitors and JavaFX rendering. Live global hooks, OS tray restoration, MySQL and cross-platform packaging still require environment-specific testing.

The shaded JAR also started in demo mode with its tray disabled and a separate in-memory database. It saved two synthetic predictions through the refitted loopback service before the test runner stopped the process. This smoke check exercised the packaged launcher. Normal shutdown and deletion are exercised separately in the JavaFX tests.

## Questions for a technical review

The strongest evidence is the separation of data collection, participant-grouped validation and deployment semantics. A reviewer can ask why an excellent in-sample fit failed on new participants, why a median can beat the selected mean on MAE, or why the monitor remains usable without predictions. Walk through the saved fold assignments, the baseline preference rule and the missing-service test.

The remaining research risk is transfer from controlled condition blocks to open-ended desktop sessions. A new, consented cohort with synchronized questionnaire responses is needed to test that assumption. Engineering work beyond a local research deployment includes pagination for large exports, bounded retention for long sessions and an explicit schema migration strategy for any new model generations.
