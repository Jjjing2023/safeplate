# SafePlate

Find nearby restaurants that can safely accommodate a gluten-free diet, backed by evidence from real reviews.

Tap **Find GF food near me** on your phone. SafePlate searches nearby places, reads their reviews with an LLM, and returns a ranked list. Each result shows a safety level, the distance, and the review quote the level is based on.

<p align="center">
  <img src="docs/screenshot.png" alt="SafePlate on iPhone" width="300">
</p>

## How it works

```
Phone (PWA) ── GET /api/search?lat&lng ──▶ Spring Boot
                                            │
  Google Places Text Search (contextual reviews)
        → radius filter + caps (10 places × 3 reviews)
        → LLM classifies each review  (cached per place)
        → rule engine assigns level
        → rank by level, then distance
                                            │
Phone ◀──────────── JSON ───────────────────┘
```

**LLM classifies, rules decide.** The LLM only labels each review as POSITIVE, NEGATIVE, BOILERPLATE or IRRELEVANT, and extracts a supporting quote. Deterministic, unit-tested rules turn those labels into a level:

| Level   | Rule                                                 |
| ------- | ---------------------------------------------------- |
| RED     | any negative evidence (hidden from results)          |
| GREEN   | at least one positive review                         |
| YELLOW  | positive evidence from the restaurant's website only |
| UNKNOWN | no usable evidence                                   |

In food safety, mistakes cost different amounts: calling an unsafe place safe is much worse than the reverse. Keeping the final decision in code makes it predictable, testable and easy to audit.

## Evaluation

The classifier was evaluated on a 78-item hand-labeled set: real review text, restaurant website text, and synthetic trap cases such as barley or "gluten-friendly". The harness reports accuracy, a confusion matrix, latency, and whether each quote actually appears in the source text.

| Prompt | Accuracy |
| ------ | -------- |
| v1     | 76.9%    |
| v2     | 89.7%    |
| v3     | 93.6%    |

The migration from raw Ollama HTTP calls to langchain4j was checked on the same set (73/78, same errors). Labeled data is kept out of this repo; see [docs/labeling-guide.md](docs/labeling-guide.md) and a fake sample in `src/test/resources`.

## Performance

Each review classification takes about 4 s on a local model.

|                      | Search time    |
| -------------------- | -------------- |
| Initial              | 5.5 min        |
| Radius filter + caps | 2.2 min (cold) |
| Per-place cache hit  | 0.7 s          |

The cache stores the assessment by place ID. Distance depends on where the user is, so it is recomputed on every search. Assessments built from partial evidence (failed classifications) are never cached.

## Tech stack

Java 21 · Spring Boot 3 · langchain4j · Ollama (qwen3:8b) · Google Places API (New) · vanilla JS PWA · JUnit 5

## Running locally

Requirements: Java 21, Maven, [Ollama](https://ollama.com) with `qwen3:8b`, and a Google Places API key.

```bash
ollama pull qwen3:8b
export PLACES_API_KEY=your-key
mvn spring-boot:run
```

Open http://localhost:8080. Run tests with `mvn test`.

## Status and roadmap

Working MVP: phone PWA, REST API, classification, rules, cache.

Next:

- Hosted LLM behind the existing `EvidenceClassifier` interface, compared on the eval set before switching
- Postgres-backed cache and cloud deployment
- Agentic evidence gathering for low-evidence places (tool calls with a budget, verified quotes; the agent never assigns the level)
- Dairy-free support
