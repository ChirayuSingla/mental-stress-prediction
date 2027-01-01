# SWELL-KW data and provenance

Use a locally licensed copy of `Behavioral-features - per minute.xlsx`. Preprocessing reads the `SWELLdata` sheet. Keep the raw workbook, derived observations and preprocessing audit private.

| Stage | Data |
| --- | --- |
| Raw workbook | 3,139 minute rows, 172 columns, 25 participants |
| Labeled task minutes | 2,688 rows after excluding 451 unlabeled relaxation minutes |
| Training observations | 75 participant, block, and condition groups |

The target is the continuous questionnaire field `Stress`, renamed `stress`. Training uses computer-interaction measurements. The [experiment protocol](../../docs/experiments.md) describes missing counters and derived ratios.

Preprocessing creates `processed/swell_aggregated.csv` and `processed/preprocessing_audit.json`. Training and experiments read both. Keep the audit alongside its matching CSV, including when using the custom `--data` option. A mismatch requires another preprocessing run from the licensed source. Verification assumes a trusted local audit and original source.

The three task conditions are neutral work, interruption and time pressure. The supervised matrix excludes identities, condition, demographic columns, physiological signals, video features and other questionnaire responses. Missing counters invalidate related ratios before averaging. The training folds fit median imputation. The source includes editing ratios above one, which are retained in the exploratory data.

Follow the [setup instructions](../../README.md#reproduce-the-model) to run the preprocessor before training. Synthetic data is for demonstrations and tests. The training and evaluation entry points check the provenance and synthetic flags before fitting. `LIVE_DESKTOP` exports carry separate ordinal self-reports and cannot serve as SWELL questionnaire observations.

Cite Koldijk et al. (ICMI 2014) and follow the SWELL-KW download agreement. [Dataset paper](https://doi.org/10.1145/2663204.2663257)
