package dev.sbomwatch.inventory.parse;

import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sbomwatch.common.web.ApiException;
import org.springframework.http.HttpStatus;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * Works out which format an upload is from its content, not its file name, then parses it.
 * Anything unrecognised is refused with 415; a recognised file that will not parse is 422.
 */
public final class SbomParser {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern PINNED_LINE = Pattern.compile("(?m)^\\s*[A-Za-z0-9][A-Za-z0-9._-]*\\s*==\\s*[0-9]");
    static {
        JSON.getFactory().setStreamReadConstraints(StreamReadConstraints.builder()
                .maxDocumentLength(4_000_000).maxNestingDepth(64).maxStringLength(1_000_000).build());
    }

    private SbomParser() {
    }

    public static ParseResult parse(byte[] bytes, int maxComponents) {
        if (bytes.length == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The file is empty");
        }
        String start = firstNonWhitespace(bytes);
        if (start.startsWith("{")) {
            JsonNode root = readJson(bytes);
            if ("CycloneDX".equals(root.path("bomFormat").asText())) {
                return CycloneDxParser.parse(root, maxComponents);
            }
            if (root.has("lockfileVersion")) {
                return cap(NpmLockfileParser.parse(root), maxComponents);
            }
            throw unsupported();
        }
        if (start.startsWith("<")) {
            return cap(MavenPomParser.parse(bytes), maxComponents);
        }
        String text = decodeText(bytes);
        if (PINNED_LINE.matcher(text).find()) {
            return cap(PyPiRequirementsParser.parse(text), maxComponents);
        }
        throw unsupported();
    }

    private static ParseResult cap(ParseResult result, int maxComponents) {
        if (result.components().size() > maxComponents) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "This file lists more than " + maxComponents + " packages");
        }
        return result;
    }

    private static JsonNode readJson(byte[] bytes) {
        try {
            return JSON.readTree(bytes);
        } catch (Exception e) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "The JSON file could not be read");
        }
    }

    private static String decodeText(byte[] bytes) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
            if (text.indexOf('\0') >= 0) {
                throw unsupported();
            }
            return text;
        } catch (CharacterCodingException e) {
            throw unsupported();
        }
    }

    private static String firstNonWhitespace(byte[] bytes) {
        for (byte b : bytes) {
            if (!Character.isWhitespace((char) (b & 0xFF)) && b != (byte) 0xEF && b != (byte) 0xBB && b != (byte) 0xBF) {
                return String.valueOf((char) (b & 0xFF));
            }
        }
        return "";
    }

    private static ApiException unsupported() {
        return new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Unsupported file. Upload a package-lock.json, a pom.xml, a requirements.txt with pinned versions, or a CycloneDX JSON SBOM.");
    }
}
