import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;

/**
 * CodeDNA — Code Fingerprint Analyzer
 * Java backend: tokenizes code and serves analysis as JSON over HTTP
 * Run: javac -d out src/CodeDNA.java && cd out && java CodeDNA
 * Then open web/index.html in your browser
 */
public class CodeDNA {

    public static void main(String[] args) throws Exception {
        int port = 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        // CORS-enabled analyze endpoint
        server.createContext("/analyze", exchange -> {
            // Handle CORS preflight
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "POST, OPTIONS");
            exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");

            if (exchange.getRequestMethod().equalsIgnoreCase("OPTIONS")) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            // Read request body
            String body = new String(exchange.getRequestBody().readAllBytes());
            String code = extractJson(body, "code");
            String lang = extractJson(body, "language");
            if (code == null) code = "";
            if (lang == null) lang = "java";

            // Analyze
            Analyzer analyzer = new Analyzer(code, lang);
            String json = analyzer.toJson();

            byte[] response = json.getBytes();
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.getResponseBody().close();
        });

        server.setExecutor(null);
        server.start();
        System.out.println("╔══════════════════════════════════════╗");
        System.out.println("║     CodeDNA Server Running           ║");
        System.out.println("║     http://localhost:" + port + "           ║");
        System.out.println("║     Open web/index.html to use       ║");
        System.out.println("╚══════════════════════════════════════╝");
    }

    // Simple JSON field extractor (no external libs needed)
    static String extractJson(String json, String key) {
        String pattern = "\"" + key + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"";
        Matcher m = Pattern.compile(pattern, Pattern.DOTALL).matcher(json);
        if (m.find()) return m.group(1).replace("\\n", "\n").replace("\\t", "\t").replace("\\\"", "\"");
        return null;
    }
}

// ─── Core Analyzer ────────────────────────────────────────────────────────────

class Analyzer {
    private final String code;
    private final String language;
    private final String[] lines;

    // Token type counts
    private int keywords = 0, operators = 0, literals = 0,
                identifiers = 0, comments = 0, brackets = 0;

    // Structural metrics
    private int maxNesting = 0, totalNesting = 0;
    private int blankLines = 0, commentLines = 0;
    private int longestLine = 0;
    private int totalTokens = 0;

    // Per-line data for waveform
    private final List<Integer> lineLengths = new ArrayList<>();
    private final List<Integer> lineNesting = new ArrayList<>();
    private final List<String>  lineTypes   = new ArrayList<>(); // dominant token type per line

    // Keyword frequency map
    private final Map<String, Integer> keywordFreq = new LinkedHashMap<>();

    // Language keyword sets
    private static final Map<String, String[]> KEYWORDS = new HashMap<>();
    static {
        KEYWORDS.put("java",   new String[]{"public","private","protected","class","interface","extends",
                "implements","new","return","if","else","for","while","do","switch","case","break",
                "continue","try","catch","finally","throw","throws","import","package","static",
                "final","void","int","long","double","float","boolean","char","byte","short","null","true","false"});
        KEYWORDS.put("python", new String[]{"def","class","import","from","return","if","elif","else",
                "for","while","try","except","finally","with","as","pass","break","continue",
                "lambda","yield","None","True","False","and","or","not","in","is","global","nonlocal"});
        KEYWORDS.put("javascript", new String[]{"function","const","let","var","return","if","else",
                "for","while","do","switch","case","break","continue","try","catch","finally",
                "class","extends","new","this","typeof","instanceof","import","export","default",
                "async","await","null","undefined","true","false","=>"});
        KEYWORDS.put("c",      new String[]{"int","float","double","char","void","if","else","for",
                "while","do","switch","case","break","continue","return","struct","union","enum",
                "typedef","static","const","sizeof","include","define","NULL"});
    }

    Analyzer(String code, String language) {
        this.code = code;
        this.language = language.toLowerCase();
        this.lines = code.split("\n", -1);
        analyze();
    }

    void analyze() {
        String[] kws = KEYWORDS.getOrDefault(language, KEYWORDS.get("java"));
        Set<String> kwSet = new HashSet<>(Arrays.asList(kws));

        // Initialize keyword frequency
        for (String kw : kws) keywordFreq.put(kw, 0);

        int currentNesting = 0;
        boolean inBlockComment = false;

        for (String line : lines) {
            String trimmed = line.trim();
            lineLengths.add(line.length());
            if (line.length() > longestLine) longestLine = line.length();

            // Blank lines
            if (trimmed.isEmpty()) { blankLines++; lineTypes.add("blank"); lineNesting.add(currentNesting); continue; }

            // Comment detection
            boolean isCommentLine = false;
            if (inBlockComment) { commentLines++; comments++; isCommentLine = true; }
            if (trimmed.startsWith("//") || trimmed.startsWith("#")) { commentLines++; comments++; isCommentLine = true; }
            if (trimmed.contains("/*")) inBlockComment = true;
            if (trimmed.contains("*/")) inBlockComment = false;

            // Nesting tracking
            for (char c : line.toCharArray()) {
                if (c == '{' || c == '(' || c == '[') { currentNesting++; brackets++; }
                if (c == '}' || c == ')' || c == ']') { currentNesting = Math.max(0, currentNesting - 1); brackets++; }
            }
            if (currentNesting > maxNesting) maxNesting = currentNesting;
            totalNesting += currentNesting;
            lineNesting.add(currentNesting);

            // Token counting per line
            int lineKw = 0, lineOp = 0, lineLit = 0, lineId = 0;

            // Tokenize with regex
            Pattern tokenPattern = Pattern.compile(
                "\"[^\"]*\"|'[^']*'" +             // string literals
                "|\\b\\d+\\.?\\d*\\b" +             // numeric literals
                "|[+\\-*/%=<>!&|^~?:]++" +          // operators
                "|\\b[a-zA-Z_][a-zA-Z0-9_]*\\b"     // identifiers/keywords
            );
            Matcher m = tokenPattern.matcher(line);

            while (m.find()) {
                String token = m.group();
                totalTokens++;

                if (token.startsWith("\"") || token.startsWith("'") || token.matches("\\d+.*")) {
                    literals++; lineLit++;
                } else if (token.matches("[+\\-*/%=<>!&|^~?:]+")) {
                    operators++; lineOp++;
                } else if (kwSet.contains(token)) {
                    keywords++; lineKw++;
                    keywordFreq.merge(token, 1, Integer::sum);
                } else {
                    identifiers++; lineId++;
                }
            }

            // Dominant type for this line
            if (isCommentLine) lineTypes.add("comment");
            else if (lineKw >= lineId && lineKw > 0) lineTypes.add("keyword");
            else if (lineLit > lineOp && lineLit > 0) lineTypes.add("literal");
            else if (lineOp > 0) lineTypes.add("operator");
            else lineTypes.add("identifier");
        }
    }

    String toJson() {
        // Build top keywords list
        List<Map.Entry<String, Integer>> topKw = new ArrayList<>(keywordFreq.entrySet());
        topKw.sort((a, b) -> b.getValue() - a.getValue());
        topKw = topKw.subList(0, Math.min(10, topKw.size()));

        // Build line data arrays
        StringBuilder lineLenArr   = new StringBuilder("[");
        StringBuilder lineNestArr  = new StringBuilder("[");
        StringBuilder lineTypeArr  = new StringBuilder("[");
        for (int i = 0; i < lineLengths.size(); i++) {
            if (i > 0) { lineLenArr.append(","); lineNestArr.append(","); lineTypeArr.append(","); }
            lineLenArr.append(lineLengths.get(i));
            lineNestArr.append(lineNesting.get(i));
            lineTypeArr.append("\"").append(lineTypes.get(i)).append("\"");
        }
        lineLenArr.append("]"); lineNestArr.append("]"); lineTypeArr.append("]");

        // Top keywords JSON
        StringBuilder kwJson = new StringBuilder("[");
        for (int i = 0; i < topKw.size(); i++) {
            if (i > 0) kwJson.append(",");
            kwJson.append("{\"word\":\"").append(topKw.get(i).getKey())
                  .append("\",\"count\":").append(topKw.get(i).getValue()).append("}");
        }
        kwJson.append("]");

        // Compute a simple "personality score" (0-100) per trait
        int totalLines = lines.length;
        int complexity  = Math.min(100, maxNesting * 12 + (keywords * 100 / Math.max(1, totalTokens)));
        int verbosity   = Math.min(100, longestLine);
        int abstraction = Math.min(100, (identifiers * 100) / Math.max(1, totalTokens));
        int structure   = Math.min(100, (brackets * 100) / Math.max(1, totalTokens));
        int literacy    = Math.min(100, (comments * 100) / Math.max(1, totalLines));

        // DNA hash — deterministic fingerprint seed from code content
        long hash = 0;
        for (char c : code.toCharArray()) hash = hash * 31 + c;

        return "{"
            + "\"language\":\"" + language + "\","
            + "\"totalLines\":" + totalLines + ","
            + "\"totalTokens\":" + totalTokens + ","
            + "\"keywords\":" + keywords + ","
            + "\"identifiers\":" + identifiers + ","
            + "\"operators\":" + operators + ","
            + "\"literals\":" + literals + ","
            + "\"comments\":" + comments + ","
            + "\"brackets\":" + brackets + ","
            + "\"maxNesting\":" + maxNesting + ","
            + "\"blankLines\":" + blankLines + ","
            + "\"commentLines\":" + commentLines + ","
            + "\"longestLine\":" + longestLine + ","
            + "\"complexity\":" + complexity + ","
            + "\"verbosity\":" + verbosity + ","
            + "\"abstraction\":" + abstraction + ","
            + "\"structure\":" + structure + ","
            + "\"literacy\":" + literacy + ","
            + "\"dnaHash\":" + hash + ","
            + "\"topKeywords\":" + kwJson + ","
            + "\"lineLengths\":" + lineLenArr + ","
            + "\"lineNesting\":" + lineNestArr + ","
            + "\"lineTypes\":" + lineTypeArr
            + "}";
    }
}
