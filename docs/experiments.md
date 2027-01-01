# SWELL-KW experiment protocol

## From minutes to outcomes

The source workbook has 3,139 minute records. Preprocessing removes 451 relaxation rows and verifies a consistent questionnaire label per participant, block and condition. Aggregation leaves one row for each of N, I and T per participant. The 75 blocks belong to only 25 independent participant groups. Treating 2,688 repeated minute labels as independent observations would overweight long blocks and distort uncertainty.

The outlier audit found 61 minutes with an error-key ratio above one. Backspace or delete operations can outnumber newly entered characters. A small denominator can therefore produce a large value. The pipeline preserves this ratio. Missing source counts invalidate dependent ratios for that minute. Observed values contribute to block means. Remaining missing feature values use median imputation fitted only on training participants.

## Selection rule

For each of five outer splits, hold back all three conditions for five participants. Within the remaining 20 participants, four grouped folds compare constant references, regularized linear models, log transforms, support vector regression and two forest configurations. Fixed seeds control the stochastic estimators. Each inner pipeline learns imputation and scaling on its own training subset.

The minimum pooled inner MAE plus the standard error of that candidate's four fold MAEs defines the eligibility cutoff. If the training mean qualifies, select it. Otherwise choose an eligible median or the candidate with the lowest MAE. This favors a simpler reference when the apparent gain is small. Four correlated validation folds make that standard error an approximate selection heuristic.

Each outer test participant receives predictions from a pipeline fitted without their questionnaire labels. After evaluation, apply the same selection rule to all 25 development participants and refit the winner. The scatter and held-out CSV use the five outer pipelines. The desktop loads the full-data refit.

## Results of the reproduced run

Each outer training group selected DummyMean. Scores varied between folds because the training participants changed. The final refit returns 3.30 for every valid desktop vector.

| Procedure | MAE | RMSE | R² |
|---|---:|---:|---:|
| Nested procedure | 1.8772 | 2.2850 | −0.0539 |
| Mean reference | 1.8772 | 2.2850 | −0.0539 |
| Median reference | 1.8693 | 2.3811 | −0.1443 |
| Previous desktop forest | 2.1123 | 2.5614 | −0.3242 |

The previous forest achieved training MAE 0.8747. The increase to 2.1123 on new participants suggests overfitting. The sample has only five labeled observations per deployed input. Repeated analysis on this cohort also limits the independence of further comparisons. The fitted reference has zero feature contributions. A change in population MAE cannot establish stress within an individual session.

## Desktop measurement differences

The forest using only the two workbook application features reached MAE 1.8222 in the exploratory comparison. That pair includes tab focus switches, which foreground process polling cannot measure. A process switch counter covers a different event. Copying its value into the tab-focus column would manufacture a second signal. The deployed procedure uses 15 measured inputs and evaluates the mean reference alongside the candidate regressors.

The condition summary uses the fixed 15-column research comparator for each condition. In the verification run its held-out MAE ranged from 1.7106 in neutral work to 2.5604 during time pressure. These are descriptive forest results. The deployed reference is evaluated in the table above.

## Reproducing the analysis

Follow the [workbook and training steps](../README.md). The training command produces the nested selection results and exploratory model grid. The experiment runner adds feature-group comparisons, distance sensitivity, research-forest importance and condition summaries. Take the following outputs from the same run.

| Path under ml/results | Question |
|---|---|
| nested_metrics.csv | What error did the complete selection procedure achieve? |
| nested_evaluation.json | Who was held out, what won, and how large was the fitting gap? |
| selected_oof_predictions.csv | Does every block have one outer prediction? |
| development_selection.csv | Which model won on all development participants? |
| exp1_model_comparison.csv | How did fixed models compare on the 15 desktop inputs? |
| exp1_actual_vs_predicted.png | How do pooled nested predictions compare with questionnaire responses? |
| exp2_feature_groups.csv | What happens in a single-modality ablation? |
| exp5_condition_stress_summary.csv | How do held-out errors vary across working conditions for the selected research regressor? |

Experiment 4 studies a research forest with the full distance-excluded feature set. Its fitted importance and SHAP summaries describe that forest. Participant-held-out permutation scores address a different question about sensitivity to column shuffling on unseen participants. Experiment 5 defaults to RandomForest and the 15 deployment columns. The exploratory comparisons reuse the study cohort, so a promising subgroup result needs independent replication.

CSV files containing participant IDs and condition labels stay local. The audit records workbook and processed hashes for reproduction. [SWELL provenance](../ml/data/README.md)
