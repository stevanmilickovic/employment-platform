package com.employmentplatform.application.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

import com.employmentplatform.application.domain.ApplicationRecords.Cv;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Component
public class CvValidator {

    private final long maxBytes;
    private final Set<String> extensions;

    public CvValidator(@Value("${app.applications.cv.max-size:15MB}") DataSize maxSize,
                       @Value("${app.applications.cv.extensions:pdf,doc,docx,odt,rtf,jpg,jpeg,png,webp,heic}")
                       Set<String> extensions) {
        maxBytes = maxSize.toBytes();
        this.extensions = extensions;
    }

    public Cv validate(MultipartFile upload) throws IOException {
        if (upload.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A CV is required");
        }
        if (upload.getSize() > maxBytes) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "CV exceeds the size limit");
        }
        String original = upload.getOriginalFilename();
        String filename = original == null ? "" : original.replace('\\', '/');
        filename = filename.substring(filename.lastIndexOf('/') + 1).strip();
        int dot = filename.lastIndexOf('.');
        if (dot <= 0 || filename.length() > 255 || filename.chars().anyMatch(Character::isISOControl)) {
            throw unsupported();
        }
        String extension = filename.substring(dot + 1).toLowerCase(Locale.ROOT);
        byte[] content = upload.getBytes();
        if (!extensions.contains(extension) || !matches(extension, content)) {
            throw unsupported();
        }
        return new Cv(filename, content);
    }

    private static boolean matches(String extension, byte[] content) throws IOException {
        String header = new String(content, 0, Math.min(32, content.length), StandardCharsets.ISO_8859_1);
        String hex = HexFormat.of().formatHex(content, 0, Math.min(8, content.length));
        return switch (extension) {
            case "pdf" -> header.startsWith("%PDF-");
            case "doc" -> hex.equals("d0cf11e0a1b11ae1");
            case "docx" -> hex.startsWith("504b0304") && containsEntry(content, "word/document.xml");
            case "odt" -> hex.startsWith("504b0304") && containsEntry(content, "META-INF/manifest.xml")
                    && containsEntry(content, "content.xml");
            case "rtf" -> header.startsWith("{\\rtf");
            case "jpg", "jpeg" -> hex.startsWith("ffd8ff");
            case "png" -> hex.equals("89504e470d0a1a0a");
            case "webp" -> header.startsWith("RIFF") && header.startsWith("WEBP", 8);
            case "heic" -> header.startsWith("ftyp", 4) && header.substring(8).matches("(?s).*(heic|heix|mif1|msf1).*");
            default -> false;
        };
    }

    private static boolean containsEntry(byte[] content, String name) throws IOException {
        Path path = Files.createTempFile("application-cv-", ".zip");
        try {
            Files.write(path, content);
            try (ZipFile zip = new ZipFile(path.toFile())) {
                return zip.getEntry(name) != null;
            } catch (ZipException invalidArchive) {
                return false;
            }
        } finally {
            Files.deleteIfExists(path);
        }
    }

    private static ResponseStatusException unsupported() {
        return new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported CV format");
    }
}
