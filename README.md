# 🧬 CodeDNA — Code Fingerprint Visualizer

> Every program has a unique DNA. CodeDNA finds it.

Paste any code → get a stunning visual fingerprint based on its structure, token types, nesting depth, and keyword patterns. No two programs look the same.

---

## 📁 Project Structure

```
CodeDNA/
├── src/
│   └── CodeDNA.java       ← Java backend (tokenizer + HTTP server)
├── web/
│   └── index.html         ← Full frontend (all-in-one HTML/CSS/JS)
├── out/                   ← Compiled classes (auto-generated)
├── run.sh                 ← Linux/macOS launcher
├── run.bat                ← Windows launcher
└── README.md
```

---

## 🚀 How to Run

### Option A — With Java Backend (full experience)
```bash
# Linux/macOS
chmod +x run.sh && ./run.sh

# Windows
run.bat
```
This compiles the Java tokenizer, starts an HTTP server on port 8080, and opens the web UI.

### Option B — Browser Only (no Java needed)
Just open `web/index.html` directly in your browser.
The frontend has a built-in JS fallback analyzer — it does the same analysis in the browser if the Java server isn't running.

---

## 🎨 Visualizations

| Mode | What it shows |
|---|---|
| **DNA Helix** | Lines as nodes on a spinning double helix, colored by token type |
| **Radial** | Lines radiate from center — length = radius, type = color |
| **Scatter** | X = nesting depth, Y = line length — reveals code shape |
| **Bars** | Classic bar chart with nesting overlay and pulse animation |

---

## 🧠 What gets analyzed

| Metric | Description |
|---|---|
| Keywords | Reserved words count + frequency |
| Identifiers | Variable/method names |
| Operators | `+`, `=`, `<`, etc. |
| Literals | Strings, numbers |
| Comments | Single and block |
| Nesting depth | `{` `(` `[` tracking per line |
| DNA Hash | Deterministic fingerprint from code content |

**Code Personality Traits:**
- **Complexity** — how deep does it nest + keyword density
- **Verbosity** — how long are the lines
- **Abstraction** — how many identifiers vs keywords
- **Structure** — bracket density
- **Literacy** — comment ratio

---

## 🧪 Java Concepts Used

| Concept | Where |
|---|---|
| `com.sun.net.httpserver` | Built-in Java HTTP server (no Spring needed) |
| `Pattern` / `Matcher` | Regex-based tokenizer |
| `HashMap` / `ArrayList` | Frequency counting and data storage |
| JSON string builder | Manual JSON serialization |
| CORS headers | Cross-origin support for browser client |

---

## 📄 Resume Description

> Developed CodeDNA, a source code analysis tool that applies compiler design principles — including lexical tokenization via regular expressions and structural parsing — to generate unique visual "fingerprints" of programs. The Java backend implements a custom tokenizer that classifies tokens into keywords, identifiers, operators, and literals, computes structural metrics such as nesting depth and line complexity, and serves results via a built-in HTTP server. The HTML5 Canvas frontend renders four real-time animated visualizations (DNA helix, radial burst, scatter plot, bar waveform) based on per-line analysis data.
