from __future__ import annotations

from datetime import datetime, timezone
from pathlib import Path
from typing import List, Tuple

import joblib
import numpy as np
import pandas as pd
from scipy.sparse import hstack
from sklearn.calibration import CalibratedClassifierCV
from sklearn.ensemble import VotingClassifier
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, f1_score, precision_score, recall_score, roc_auc_score
from sklearn.model_selection import train_test_split
from sklearn.naive_bayes import MultinomialNB

from app.schemas import ModelMetrics
from data.dataset_builder import load_training_dataframe

MODEL_PATH = Path(__file__).resolve().parent.parent / "data" / "trusthire_nlp_model.joblib"


def _combine_text(row: pd.Series) -> str:
    parts = [
        str(row.get("title", "")),
        str(row.get("company_profile", "")),
        str(row.get("description", "")),
        str(row.get("requirements", "")),
        str(row.get("benefits", "")),
        str(row.get("employment_type", "")),
    ]
    return " ".join(p.strip() for p in parts if p and str(p).strip())


def _extract_structural_features(df: pd.DataFrame) -> np.ndarray:
    missing_profile = (df["company_profile"].astype(str).str.strip().str.len() < 20).astype(float).values
    telecommuting = pd.to_numeric(df.get("telecommuting", 0), errors="coerce").fillna(0).astype(float).values
    has_logo = pd.to_numeric(df.get("has_company_logo", 0), errors="coerce").fillna(0).astype(float).values
    return np.vstack([missing_profile, telecommuting, 1.0 - has_logo]).T


class FraudNlpClassifier:
    """Calibrated ensemble (TF-IDF LogisticRegression + MultinomialNB + EMSCAD structural features)."""

    def __init__(self) -> None:
        self.vectorizer: TfidfVectorizer | None = None
        self.classifier: VotingClassifier | None = None
        self.lr_explain: LogisticRegression | None = None
        self.metrics: ModelMetrics | None = None

    def ensure_loaded(self) -> None:
        if self.vectorizer is not None and self.classifier is not None and self.metrics is not None:
            return
        if MODEL_PATH.exists():
            bundle = joblib.load(MODEL_PATH)
            if "lr_explain" in bundle:
                self.vectorizer = bundle["vectorizer"]
                self.classifier = bundle["classifier"]
                self.lr_explain = bundle["lr_explain"]
                self.metrics = ModelMetrics(**bundle["metrics"])
                return
        self.train()

    def train(self) -> ModelMetrics:
        df, dataset_source = load_training_dataframe()
        texts = df.apply(_combine_text, axis=1)
        y = df["fraudulent"].astype(int).values
        struct = _extract_structural_features(df)

        idx = np.arange(len(df))
        idx_train, idx_test = train_test_split(idx, test_size=0.25, random_state=42, stratify=y)

        vectorizer = TfidfVectorizer(
            ngram_range=(1, 2),
            max_features=8000,
            min_df=2,
            stop_words="english",
            sublinear_tf=True,
        )
        X_train_text = vectorizer.fit_transform(texts.iloc[idx_train])
        X_test_text = vectorizer.transform(texts.iloc[idx_test])

        X_train = hstack([X_train_text, struct[idx_train]])
        X_test = hstack([X_test_text, struct[idx_test]])

        lr_base = LogisticRegression(max_iter=1000, class_weight="balanced", C=2.0, random_state=42)
        lr_base.fit(X_train, y[idx_train])

        lr_calibrated = CalibratedClassifierCV(
            LogisticRegression(max_iter=1000, class_weight="balanced", C=2.0, random_state=42),
            cv=3,
            method="sigmoid",
        )
        nb = MultinomialNB(alpha=0.5)
        ensemble = VotingClassifier(
            estimators=[("lr_cal", lr_calibrated), ("nb", nb)],
            voting="soft",
            weights=[0.75, 0.25],
        )
        ensemble.fit(X_train, y[idx_train])

        probs = ensemble.predict_proba(X_test)[:, 1]
        preds = (probs >= 0.5).astype(int)

        feature_names = list(vectorizer.get_feature_names_out()) + [
            "[missing_company_profile]",
            "[telecommuting]",
            "[no_company_logo]",
        ]
        coefs = lr_base.coef_[0]
        top_fraud_idx = np.argsort(coefs)[-12:][::-1]
        top_legit_idx = np.argsort(coefs)[:12]

        metrics = ModelMetrics(
            model_type="Calibrated Ensemble: TF-IDF (1-2 gram) LogisticRegression + MultinomialNB + EMSCAD Structural",
            dataset_source=dataset_source,
            sample_count=int(len(df)),
            fraud_count=int(y.sum()),
            legit_count=int((1 - y).sum()),
            accuracy=round(float(accuracy_score(y[idx_test], preds)), 4),
            precision=round(float(precision_score(y[idx_test], preds, zero_division=0)), 4),
            recall=round(float(recall_score(y[idx_test], preds, zero_division=0)), 4),
            f1_score=round(float(f1_score(y[idx_test], preds, zero_division=0)), 4),
            roc_auc=round(float(roc_auc_score(y[idx_test], probs)), 4),
            top_fraud_terms=[feature_names[i] for i in top_fraud_idx],
            top_legit_terms=[feature_names[i] for i in top_legit_idx],
            trained_at=datetime.now(timezone.utc).isoformat(),
        )

        self.vectorizer = vectorizer
        self.classifier = ensemble
        self.lr_explain = lr_base
        self.metrics = metrics

        MODEL_PATH.parent.mkdir(parents=True, exist_ok=True)
        joblib.dump(
            {
                "vectorizer": vectorizer,
                "classifier": ensemble,
                "lr_explain": lr_base,
                "metrics": metrics.model_dump(),
            },
            MODEL_PATH,
        )
        return metrics

    def predict(
        self,
        title: str,
        company_profile: str,
        description: str,
        requirements: str,
        benefits: str,
        employment_type: str,
        telecommuting: bool,
        has_company_logo: bool,
    ) -> Tuple[float, List[str]]:
        self.ensure_loaded()
        assert self.vectorizer is not None and self.classifier is not None and self.lr_explain is not None

        text = " ".join(
            p.strip()
            for p in [title, company_profile, description, requirements, benefits, employment_type]
            if p and p.strip()
        )
        X_text = self.vectorizer.transform([text])
        missing_profile = 1.0 if len((company_profile or "").strip()) < 20 else 0.0
        X_struct = np.array([[missing_profile, 1.0 if telecommuting else 0.0, 0.0 if has_company_logo else 1.0]])
        X = hstack([X_text, X_struct])

        prob = float(self.classifier.predict_proba(X)[0, 1])

        feature_names = list(self.vectorizer.get_feature_names_out()) + [
            "missing_company_profile",
            "telecommuting",
            "no_company_logo",
        ]
        coefs = self.lr_explain.coef_[0]
        x_dense = X.toarray()[0]
        contributions = x_dense * coefs
        pos_idx = [i for i in np.argsort(contributions)[::-1] if contributions[i] > 0.05][:6]
        top_features = [feature_names[i] for i in pos_idx]
        return prob, top_features
