"""Experiments 2–5: Scientific Ablation, Reliability & Explainability on SWELL-KW.

Run after training/train.py.
  2. Feature-group ablation (Keyboard, Mouse, App, Keyboard+Mouse, Multimodal)
  3. SnMouseDistance reliability ablation across all candidate regressors
  4. Feature importance (Gini impurity, Permutation importance) and SHAP summary
  5. Condition-level stress response comparison (Neutral vs. Interruption vs. Time Pressure)

Usage:
  python evaluation/run_experiments.py
  python evaluation/run_experiments.py --data data/processed/swell_aggregated.csv --results results/
"""

import argparse
import os
import sys
from pathlib import Path
import numpy as np
import pandas as pd
import yaml
from sklearn.model_selection import GroupKFold
from sklearn.inspection import permutation_importance

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from preprocessing.features import (
    SWELL_ALL,
    DESKTOP_NO_DIST,
    SWELL_ALL_NO_MOUSE_DIST,
    FEATURE_GROUPS,
    FEATURE_DISPLAY_NAMES,
)
from preprocessing.preprocess import build_regression_matrix, load_swell_observations
from training.models import candidate_regressors
from training.train import evaluate_regression_cv, resolve_data_path
from evaluation.plots import (
    plot_group_bars,
    plot_importance,
    plot_condition_distribution,
    plot_mousedistance_comparison,
)


def main():
    ml_dir = Path(__file__).resolve().parents[1]
    default_data = str(ml_dir / "data" / "processed" / "swell_aggregated.csv")
    default_results = str(ml_dir / "results")

    ap = argparse.ArgumentParser(description="Run SWELL-KW experiments 2-5")
    ap.add_argument("--data", default=default_data, help="Path to processed SWELL CSV")
    ap.add_argument("--results", default=default_results, help="Output directory for results")
    ap.add_argument("--config", default=str(ml_dir / "config.yaml"), help="Config file")
    ap.add_argument("--model", default="RandomForest", choices=list(candidate_regressors(include_mlp=False)),
                    help="Regressor for feature ablation and condition summaries. SHAP uses the research forest.")
    args = ap.parse_args()

    cfg_path = Path(args.config)
    cfg = yaml.safe_load(cfg_path.read_text(encoding="utf-8")) if cfg_path.exists() else {}
    os.makedirs(args.results, exist_ok=True)

    seed = cfg.get("random_seed", 42)
    folds = cfg.get("cv_folds", 5)

    data_path = resolve_data_path(args.data)
    df, audit = load_swell_observations(data_path)
    tag = audit["data_mode"]
    target_col = "stress"

    print(f"\n=================================================================")
    print(f"Running Experiments 2–5 on SWELL-KW dataset [{tag}]")
    print(f"Samples: {len(df)}, Target: '{target_col}', Model: {args.model}")
    print(f"=================================================================\n")

    # ---- Experiment 2: Feature-group ablation ----
    print("[Exp 2] Feature-Group Ablation (GroupKFold CV)...")
    exp2_rows = []
    reg_models = candidate_regressors(seed, include_mlp=False)
    eval_model = reg_models[args.model]

    for gname, cols in FEATURE_GROUPS.items():
        X, y, groups = build_regression_matrix(df, cols, target_col)
        m, _ = evaluate_regression_cv(eval_model, X, y, groups, folds)
        m.update({
            "group": gname,
            "n_features": len(cols),
            "features": ";".join(cols),
            "model": args.model,
            "data_mode": tag,
        })
        exp2_rows.append(m)
        print(f"  {gname:26s} | {len(cols):2d} feats | MAE: {m['mae']:.3f} | RMSE: {m['rmse']:.3f} | R²: {m['r2']:.3f}")

    r2_df = pd.DataFrame(exp2_rows)
    exp2_csv = os.path.join(args.results, "exp2_feature_groups.csv")
    r2_df.to_csv(exp2_csv, index=False)
    plot_group_bars(
        r2_df,
        os.path.join(args.results, "exp2_feature_groups.png"),
        f"Experiment 2 — Feature-Group Ablation ({args.model})",
        False,
        cols=("mae", "rmse"),
    )

    # ---- Experiment 3: SnMouseDistance reliability ablation ----
    print("\n[Exp 3] SnMouseDistance Reliability Comparison across all regressors...")
    exp3_rows = []
    for label, cols in [("With_SnMouseDistance", SWELL_ALL),
                        ("Without_SnMouseDistance", SWELL_ALL_NO_MOUSE_DIST)]:
        X, y, groups = build_regression_matrix(df, cols, target_col)
        for mname, pipe in candidate_regressors(seed, include_mlp=False).items():
            m, _ = evaluate_regression_cv(pipe, X, y, groups, folds)
            m.update({
                "model": mname,
                "feature_set": label,
                "n_features": len(cols),
                "data_mode": tag,
            })
            exp3_rows.append(m)
            print(f"  {mname:15s} | {label:26s} | MAE: {m['mae']:.3f} | RMSE: {m['rmse']:.3f} | R²: {m['r2']:.3f}")

    r3_df = pd.DataFrame(exp3_rows)
    exp3_csv = os.path.join(args.results, "exp3_snmousedistance_reliability.csv")
    r3_df.to_csv(exp3_csv, index=False)
    plot_mousedistance_comparison(
        r3_df,
        os.path.join(args.results, "exp3_snmousedistance_reliability.png"),
        False,
    )

    # ---- Experiment 4: Feature importance & SHAP explainability ----
    print("\n[Exp 4] Feature Importance (Impurity & Permutation) + SHAP Analysis...")
    features_to_explain = SWELL_ALL_NO_MOUSE_DIST
    X, y, groups = build_regression_matrix(df, features_to_explain, target_col)

    # Train Random Forest on full data for feature importance analysis
    rf_pipe = candidate_regressors(seed, include_mlp=False)["RandomForest"]
    rf_pipe.fit(X, y)
    rf_reg = rf_pipe.named_steps["reg"]

    # Gini / variance-reduction impurity importance
    imp_series = pd.Series(rf_reg.feature_importances_, index=features_to_explain)
    imp_csv = os.path.join(args.results, "exp4_feature_importance_rf.csv")
    imp_series.sort_values(ascending=False).to_csv(imp_csv, header=["importance"])
    plot_importance(
        imp_series,
        os.path.join(args.results, "exp4_feature_importance_rf.png"),
        "Experiment 4 — Random Forest Feature Importance (Impurity Reduction)",
        False,
    )

    # Permutation importance
    from sklearn.base import clone
    fold_importances = []
    for tr, te in GroupKFold(n_splits=folds).split(X, y, groups):
        fitted = clone(rf_pipe).fit(X[tr], y[tr])
        perm = permutation_importance(fitted, X[te], y[te], n_repeats=10,
                                     scoring="neg_mean_absolute_error", random_state=seed, n_jobs=1)
        fold_importances.append(perm.importances_mean)
    perm_values = np.mean(fold_importances, axis=0)
    perm_series = pd.Series(perm_values, index=features_to_explain)
    perm_csv = os.path.join(args.results, "exp4_permutation_importance.csv")
    perm_series.sort_values(ascending=False).to_csv(perm_csv, header=["importance_mean"])
    plot_importance(
        perm_series,
        os.path.join(args.results, "exp4_permutation_importance.png"),
        "Experiment 4 — Held-out participant permutation importance (MAE increase)",
        False,
    )

    # SHAP summary plot for continuous regression
    try:
        import shap
        import matplotlib.pyplot as plt

        scaler = rf_pipe.named_steps["scaler"]
        X_scaled = scaler.transform(rf_pipe.named_steps["imputer"].transform(X))
        explainer = shap.TreeExplainer(rf_reg)
        shap_values = explainer.shap_values(X_scaled)

        # Plot SHAP summary
        plt.figure(figsize=(9, 6))
        shap.summary_plot(
            shap_values,
            X_scaled,
            feature_names=[FEATURE_DISPLAY_NAMES.get(f, f) for f in features_to_explain],
            show=False,
            max_display=15,
        )
        plt.title("Experiment 4 — SHAP Feature Attribution for Continuous Stress Prediction")
        plt.tight_layout()
        shap_png = os.path.join(args.results, "exp4_shap_summary.png")
        plt.savefig(shap_png, dpi=150)
        plt.close()

        # Mean absolute SHAP values
        mean_abs_shap = pd.Series(np.abs(shap_values).mean(axis=0), index=features_to_explain)
        mean_abs_shap.sort_values(ascending=False).to_csv(
            os.path.join(args.results, "exp4_shap_mean_abs.csv"), header=["mean_abs_shap"]
        )
        print("  SHAP analysis successfully generated.")
    except ImportError as exc:
        print(f"  [Exp 4] SHAP unavailable: {exc}")

    # ---- Experiment 5: Condition-level stress response ----
    print("\n[Exp 5] Condition-Level Stress Analysis (Neutral vs. Interruption vs. Time Pressure)...")
    # Ground truth stress distribution across experimental conditions
    cond_plot = os.path.join(args.results, "exp5_condition_stress_distribution.png")
    plot_condition_distribution(df, cond_plot, False)

    # Cross-validated predicted vs actual stress across conditions
    # Use the same deployment inputs as the fixed comparator in experiment 1.
    X, y, groups = build_regression_matrix(df, DESKTOP_NO_DIST, target_col)
    _, cv_preds = evaluate_regression_cv(eval_model, X, y, groups, folds)
    df_pred = df.copy()
    df_pred["predicted_stress"] = cv_preds
    df_pred["prediction_error"] = np.abs(df_pred["predicted_stress"] - df_pred[target_col])

    cond_summary = df_pred.groupby("condition").agg(
        actual_stress_mean=("stress", "mean"),
        actual_stress_std=("stress", "std"),
        predicted_stress_mean=("predicted_stress", "mean"),
        mae=("prediction_error", "mean"),
        count=("stress", "count"),
    ).reset_index()
    cond_summary["model"] = args.model
    cond_summary["feature_count"] = len(DESKTOP_NO_DIST)
    cond_summary["data_mode"] = tag
    cond_summary_csv = os.path.join(args.results, "exp5_condition_stress_summary.csv")
    cond_summary.to_csv(cond_summary_csv, index=False)
    print("  Condition-Level Summary:")
    print(cond_summary.to_string(index=False))

    print(f"\n[SUCCESS] Experiments 2–5 complete. All artifacts saved to: {args.results}")


if __name__ == "__main__":
    main()
