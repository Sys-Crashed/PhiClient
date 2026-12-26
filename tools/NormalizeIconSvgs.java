import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Normalizes downloaded line SVG icons to the PhiClient icon stroke weight.
 *
 * <p>Line-round icon sets commonly expand a 1/16 canvas stroke (6.25%) into filled outline
 * paths. PhiClient's existing icon family is about 8.25% of the canvas, so this tool adds a
 * proportional rounded stroke of 2% of the canvas to filled outlines. Stroke-based SVGs are set
 * directly to the 8.25% target. The conversion is idempotent and writes new files only.</p>
 */
public final class NormalizeIconSvgs {

    private static final double SOURCE_LINEROUND_STROKE_RATIO = 0.0625D;
    private static final double TARGET_STROKE_RATIO = 0.0825D;
    private static final double FILLED_OUTLINE_DELTA_RATIO =
            TARGET_STROKE_RATIO - SOURCE_LINEROUND_STROKE_RATIO;

    private static final Set<String> DRAWABLE_ELEMENTS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList("path", "circle", "ellipse", "line", "polyline",
                    "polygon", "rect")));

    private static final DecimalFormat NUMBER_FORMAT = new DecimalFormat("0.####",
            DecimalFormatSymbols.getInstance(Locale.ROOT));

    private NormalizeIconSvgs() {
    }

    /**
     * Runs the command-line workflow.
     *
     * @param args input, output and optional flags.
     * @throws Exception when parsing or writing fails.
     */
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            printUsage();
            System.exit(2);
        }

        Path input = Paths.get(args[0]).toAbsolutePath().normalize();
        Path output = Paths.get(args[1]).toAbsolutePath().normalize();
        String outputName = null;
        boolean recursive = false;
        boolean force = false;

        for (int index = 2; index < args.length; index++) {
            String option = args[index];
            if ("--name".equals(option)) {
                if (index + 1 >= args.length) {
                    throw new IllegalArgumentException("--name requires an output file name.");
                }
                outputName = args[++index];
            } else if ("--recursive".equals(option)) {
                recursive = true;
            } else if ("--force".equals(option)) {
                force = true;
            } else {
                throw new IllegalArgumentException("Unknown option: " + option);
            }
        }

        List<Job> jobs = collectJobs(input, output, outputName, recursive);
        validateTargets(jobs, force);

        int totalFilledOutlines = 0;
        int totalStrokeOnly = 0;
        for (Job job : jobs) {
            NormalizeStats stats = new NormalizeStats();
            Document document = parseSvg(job.input);
            normalizeDocument(document, stats);
            writeSvg(document, job.output);
            totalFilledOutlines += stats.filledOutlines;
            totalStrokeOnly += stats.strokeOnlyShapes;
            System.out.println(job.input.getFileName() + " -> " + job.output
                    + " [" + stats.describe() + "]");
        }

        System.out.println("Normalized " + jobs.size() + " SVG(s) to " + output
                + " (target stroke " + formatPercent(TARGET_STROKE_RATIO)
                + "; filled-outline delta " + formatPercent(FILLED_OUTLINE_DELTA_RATIO)
                + "; outlines=" + totalFilledOutlines
                + ", strokes=" + totalStrokeOnly + ").");
    }

    private static List<Job> collectJobs(Path input, Path output, String outputName,
                                         boolean recursive) throws IOException {
        if (!Files.exists(input)) {
            throw new IllegalArgumentException("Input does not exist: " + input);
        }

        List<Job> jobs = new ArrayList<Job>();
        if (Files.isRegularFile(input)) {
            if (!isSvg(input)) {
                throw new IllegalArgumentException("Input file must be an SVG: " + input);
            }
            Path target;
            if (outputName != null && !outputName.trim().isEmpty()) {
                if (!outputName.toLowerCase(Locale.ROOT).endsWith(".svg")) {
                    throw new IllegalArgumentException("--name must end with .svg.");
                }
                target = Files.isDirectory(output) || !isSvg(output)
                        ? output.resolve(outputName) : output.resolveSibling(outputName);
            } else if (isSvg(output)) {
                target = output;
            } else {
                target = output.resolve(input.getFileName());
            }
            jobs.add(new Job(input, target));
            return jobs;
        }

        if (!Files.isDirectory(input)) {
            throw new IllegalArgumentException("Input must be an SVG file or directory: " + input);
        }
        if (outputName != null && !outputName.trim().isEmpty()) {
            throw new IllegalArgumentException("--name is only valid for a single input file.");
        }
        if (isSvg(output)) {
            throw new IllegalArgumentException(
                    "Output must be a directory when the input is a directory.");
        }
        if (!output.equals(input) && output.startsWith(input)) {
            throw new IllegalArgumentException(
                    "Output directory must not be inside the input directory.");
        }

        Stream<Path> stream = recursive ? Files.walk(input) : Files.list(input);
        try {
            List<Path> files = stream
                    .filter(Files::isRegularFile)
                    .filter(NormalizeIconSvgs::isSvg)
                    .sorted()
                    .collect(Collectors.toList());
            for (Path file : files) {
                jobs.add(new Job(file, output.resolve(input.relativize(file))));
            }
        } finally {
            stream.close();
        }

        if (jobs.isEmpty()) {
            throw new IllegalArgumentException("No SVG files found under: " + input);
        }
        return jobs;
    }

    private static void validateTargets(List<Job> jobs, boolean force) {
        for (Job job : jobs) {
            if (Files.exists(job.output) && !force) {
                throw new IllegalArgumentException(
                        "Output already exists; pass --force to replace: " + job.output);
            }
        }
    }

    private static Document parseSvg(Path input) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(false);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        trySetFeature(factory, "http://apache.org/xml/features/disallow-doctype-decl", true);
        trySetFeature(factory, "http://xml.org/sax/features/external-general-entities", false);
        trySetFeature(factory, "http://xml.org/sax/features/external-parameter-entities", false);
        DocumentBuilder builder = factory.newDocumentBuilder();
        return builder.parse(input.toFile());
    }

    private static void trySetFeature(DocumentBuilderFactory factory, String feature,
                                      boolean value) {
        try {
            factory.setFeature(feature, value);
        } catch (Exception ignored) {
            // Older XML parsers may not expose every hardening feature.
        }
    }

    private static void normalizeDocument(Document document, NormalizeStats stats) {
        Element root = document.getDocumentElement();
        if (root == null || !"svg".equalsIgnoreCase(root.getTagName())) {
            throw new IllegalArgumentException("The document root is not an <svg> element.");
        }

        double canvas = canvasSize(root);
        String deltaWidth = formatNumber(FILLED_OUTLINE_DELTA_RATIO * canvas);
        String targetWidth = formatNumber(TARGET_STROKE_RATIO * canvas);
        String inheritedFill = resolveProperty(root, "fill", "black");
        String inheritedStroke = resolveProperty(root, "stroke", "none");
        boolean strokeBased = containsStrokeOnlyShape(root, inheritedFill, inheritedStroke);
        stats.strokeBased = strokeBased;
        if (strokeBased) {
            setProperty(root, "stroke-width", targetWidth);
            applyStrokeWidths(root, inheritedFill, inheritedStroke, targetWidth, stats);
        } else {
            applyFilledOutlineStrokes(root, inheritedFill, inheritedStroke, deltaWidth, stats);
        }
        if (stats.filledOutlines == 0 && stats.strokeOnlyShapes == 0) {
            throw new IllegalArgumentException("No visible drawable shapes were found.");
        }
    }

    private static boolean containsStrokeOnlyShape(Element parent, String inheritedFill,
                                                   String inheritedStroke) {
        NodeList children = parent.getChildNodes();
        for (int index = 0; index < children.getLength(); index++) {
            Node node = children.item(index);
            if (node.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element child = (Element) node;
            String tag = child.getTagName().toLowerCase(Locale.ROOT);
            String fill = resolveProperty(child, "fill", inheritedFill);
            String stroke = resolveProperty(child, "stroke", inheritedStroke);
            if (DRAWABLE_ELEMENTS.contains(tag)
                    && !isPaintVisible(fill) && isPaintVisible(stroke)) {
                return true;
            }
            if (containsStrokeOnlyShape(child, fill, stroke)) {
                return true;
            }
        }
        return false;
    }

    private static void applyStrokeWidths(Element parent, String inheritedFill,
                                          String inheritedStroke, String targetWidth,
                                          NormalizeStats stats) {
        NodeList children = parent.getChildNodes();
        for (int index = 0; index < children.getLength(); index++) {
            Node node = children.item(index);
            if (node.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element child = (Element) node;
            String tag = child.getTagName().toLowerCase(Locale.ROOT);
            String fill = resolveProperty(child, "fill", inheritedFill);
            String stroke = resolveProperty(child, "stroke", inheritedStroke);

            if (DRAWABLE_ELEMENTS.contains(tag) && isPaintVisible(stroke)) {
                setProperty(child, "stroke-width", targetWidth);
                stats.strokeOnlyShapes++;
            }

            applyStrokeWidths(child, fill, stroke, targetWidth, stats);
        }
    }

    private static void applyFilledOutlineStrokes(Element parent, String inheritedFill,
                                                  String inheritedStroke, String deltaWidth,
                                                  NormalizeStats stats) {
        NodeList children = parent.getChildNodes();
        for (int index = 0; index < children.getLength(); index++) {
            Node node = children.item(index);
            if (node.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element child = (Element) node;
            String tag = child.getTagName().toLowerCase(Locale.ROOT);
            String fill = resolveProperty(child, "fill", inheritedFill);
            String stroke = resolveProperty(child, "stroke", inheritedStroke);

            if (DRAWABLE_ELEMENTS.contains(tag) && isPaintVisible(fill)) {
                if (!isPaintVisible(stroke)) {
                    setProperty(child, "stroke", "currentColor");
                }
                setProperty(child, "stroke-width", deltaWidth);
                ensureRoundCapAndJoin(child);
                stats.filledOutlines++;
            }

            applyFilledOutlineStrokes(child, fill, stroke, deltaWidth, stats);
        }
    }

    private static double canvasSize(Element root) {
        String viewBox = root.getAttribute("viewBox");
        if (viewBox != null && !viewBox.trim().isEmpty()) {
            String[] parts = viewBox.trim().split("[,\\s]+");
            if (parts.length != 4) {
                throw new IllegalArgumentException("Unsupported viewBox: " + viewBox);
            }
            try {
                double width = Double.parseDouble(parts[2]);
                double height = Double.parseDouble(parts[3]);
                if (isFinitePositive(width) && isFinitePositive(height)) {
                    return Math.min(width, height);
                }
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("Unsupported viewBox: " + viewBox);
            }
        }

        double width = parseLength(root.getAttribute("width"));
        double height = parseLength(root.getAttribute("height"));
        if (isFinitePositive(width) && isFinitePositive(height)) {
            return Math.min(width, height);
        }
        throw new IllegalArgumentException("SVG must define a numeric viewBox or width/height.");
    }

    private static double parseLength(String raw) {
        if (raw == null) {
            return Double.NaN;
        }
        String value = raw.trim().replaceAll("(?i)px$", "");
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException exception) {
            return Double.NaN;
        }
    }

    private static boolean isFinitePositive(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value) && value > 0.0D;
    }

    private static String resolveProperty(Element element, String name, String inherited) {
        String styleValue = parseStyle(element.getAttribute("style")).get(name);
        if (styleValue != null && !styleValue.trim().isEmpty()) {
            return styleValue.trim();
        }
        if (element.hasAttribute(name)) {
            return element.getAttribute(name);
        }
        return inherited;
    }

    private static void setProperty(Element element, String name, String value) {
        Map<String, String> properties = parseStyle(element.getAttribute("style"));
        if (properties.containsKey(name)) {
            properties.put(name, value);
            element.setAttribute("style", serializeStyle(properties));
        } else {
            element.setAttribute(name, value);
        }
    }

    private static void ensureRoundCapAndJoin(Element element) {
        Map<String, String> style = parseStyle(element.getAttribute("style"));
        if (!element.hasAttribute("stroke-linecap") && !style.containsKey("stroke-linecap")) {
            setProperty(element, "stroke-linecap", "round");
        }
        if (!element.hasAttribute("stroke-linejoin") && !style.containsKey("stroke-linejoin")) {
            setProperty(element, "stroke-linejoin", "round");
        }
    }

    private static Map<String, String> parseStyle(String raw) {
        Map<String, String> properties = new LinkedHashMap<String, String>();
        if (raw == null || raw.trim().isEmpty()) {
            return properties;
        }
        String[] declarations = raw.split(";");
        for (String declaration : declarations) {
            int separator = declaration.indexOf(':');
            if (separator <= 0) {
                continue;
            }
            String key = declaration.substring(0, separator).trim().toLowerCase(Locale.ROOT);
            String value = declaration.substring(separator + 1).trim();
            if (!key.isEmpty()) {
                properties.put(key, value);
            }
        }
        return properties;
    }

    private static String serializeStyle(Map<String, String> properties) {
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<String, String> entry : properties.entrySet()) {
            if (builder.length() > 0) {
                builder.append(';');
            }
            builder.append(entry.getKey()).append(':').append(entry.getValue());
        }
        return builder.toString();
    }

    private static boolean isPaintVisible(String paint) {
        if (paint == null) {
            return false;
        }
        String normalized = paint.trim().toLowerCase(Locale.ROOT);
        return !normalized.isEmpty()
                && !"none".equals(normalized)
                && !"transparent".equals(normalized);
    }

    private static void writeSvg(Document document, Path output) throws Exception {
        Path parent = output.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        TransformerFactory factory = TransformerFactory.newInstance();
        Transformer transformer = factory.newTransformer();
        transformer.setOutputProperty(OutputKeys.ENCODING, StandardCharsets.UTF_8.name());
        transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
        transformer.setOutputProperty(OutputKeys.INDENT, "yes");
        transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
        transformer.transform(new DOMSource(document), new StreamResult(output.toFile()));
    }

    private static boolean isSvg(Path path) {
        return path != null
                && path.getFileName() != null
                && path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".svg");
    }

    private static String formatNumber(double value) {
        synchronized (NUMBER_FORMAT) {
            return NUMBER_FORMAT.format(value);
        }
    }

    private static String formatPercent(double ratio) {
        return formatNumber(ratio * 100.0D) + "%";
    }

    private static void printUsage() {
        System.out.println("Usage: NormalizeIconSvgs <input.svg|directory> "
                + "<output.svg|directory> [--name <icon.svg>] [--recursive] [--force]");
        System.out.println("  Filled-outline line icons receive a rounded 2% canvas stroke; "
                + "stroke-based icons are set directly to the 8.25% project target.");
    }

    private static final class Job {

        private final Path input;
        private final Path output;

        private Job(Path input, Path output) {
            this.input = input;
            this.output = output;
        }
    }

    private static final class NormalizeStats {

        private boolean strokeBased;
        private int filledOutlines;
        private int strokeOnlyShapes;

        private String describe() {
            return this.strokeBased
                    ? "stroke-based=" + this.strokeOnlyShapes
                    : "filled-outline=" + this.filledOutlines;
        }
    }
}
