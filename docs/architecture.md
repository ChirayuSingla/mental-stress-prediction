# Application architecture

The desktop owns collection and session state. The service loads a trusted local pipeline once per lifespan. The training scripts own feature selection and evaluation. The personal baseline stays on the desktop for comparison.

```mermaid
sequenceDiagram
    participant FX as JavaFX
    participant C as AppContext
    participant DB as H2
    participant API as FastAPI
    FX->>C: Start demo or consent to monitoring
    C->>DB: Start session
    loop Complete windows
        C->>DB: Store feature row and measured SWELL map
        C->>C: Update running means across completed windows
        opt Measurable interaction
            C->>API: POST /predict outside cycle lock
            API-->>C: Score, estimator name, prediction kind
            C->>C: Check generation after HTTP
            C->>DB: Save prediction, recommendations and exact inputs
        end
        C-->>FX: Publish current state on JavaFX thread
    end
    FX->>C: Pause or delete
    C->>C: Cancel pending window and invalidate late callbacks
```

## Failure boundaries

- A completed window can survive a service outage. A failed HTTP request leaves its score absent. The UI identifies idle input, an unavailable model and paused monitoring.
- Native hooks start after consent. Synthetic mode bypasses the hooks. A mode flag in the response must match the request before persistence.
- The observation accumulator costs O(F) per completed window and O(F) memory for F measurements. The main chart holds 30 points, each behaviour line holds 120, and category totals cover the session. Session windows and database rows still grow with elapsed collection time.
- Self-report updates use one transaction for the session and optional window. The window update checks both identifiers. Breaks update the active session immediately.
- Reports use a participant and mode filter plus a half-open local timestamp range. A left join preserves sessions without inference. If a model changes during a session, the report prefers the individual estimates and averages the available reference rows only when those estimates are absent. Schema-3 behavioral trends exclude reference rows. The session mean weights available estimates equally.
- Deployment requires 15 named inputs. The artifact checksum, fitted column order, estimator class and declared prediction kind must agree. Java verifies response type and numeric scale before storage. The configured service defaults to loopback.

The schema lives in [schema.sql](../java-app/src/main/resources/schema.sql). Embedded H2 creates its own indexes for session start, feature window time and prediction lookup. MySQL requires separate provisioning. The desktop coordinator is [AppContext.java](../java-app/src/main/java/com/stressml/util/AppContext.java). The inference checks live in [server.py](../ml/api/server.py).
