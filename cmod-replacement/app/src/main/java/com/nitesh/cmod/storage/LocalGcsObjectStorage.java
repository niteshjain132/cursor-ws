package com.nitesh.cmod.storage;

import com.nitesh.cmod.config.GcsProperties;
import com.nitesh.cmod.config.StorageProperties;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local filesystem emulator that preserves {@code gs://bucket/object} URIs for demo / CI without
 * GCP credentials. Layout mirrors GCS so external APIs can compose URIs without searching.
 */
@Component
@ConditionalOnProperty(name = "cmod.gcs.local-emulator", havingValue = "true", matchIfMissing = true)
public class LocalGcsObjectStorage implements ObjectStorage {

  private final GcsProperties gcsProperties;
  private final StorageProperties storageProperties;

  public LocalGcsObjectStorage(GcsProperties gcsProperties, StorageProperties storageProperties) {
    this.gcsProperties = gcsProperties;
    this.storageProperties = storageProperties;
  }

  @Override
  public String upload(String objectPath, Path localFile) throws Exception {
    String normalized = stripLeadingSlash(objectPath);
    Path dest = resolveObject(normalized);
    Files.createDirectories(dest.getParent());
    Files.copy(localFile, dest, StandardCopyOption.REPLACE_EXISTING);
    return toGcsUri(normalized);
  }

  @Override
  public InputStream open(String gcsUri) throws Exception {
    Path path = resolveUri(gcsUri);
    if (!Files.exists(path)) {
      throw new IllegalArgumentException("GCS object not found locally: " + gcsUri);
    }
    return Files.newInputStream(path);
  }

  @Override
  public boolean exists(String gcsUri) throws Exception {
    return Files.exists(resolveUri(gcsUri));
  }

  @Override
  public String rename(String sourceGcsUri, String destinationObjectKey) throws Exception {
    Path source = resolveUri(sourceGcsUri);
    if (!Files.exists(source)) {
      throw new IllegalArgumentException("GCS object not found locally: " + sourceGcsUri);
    }
    String destKey = stripLeadingSlash(destinationObjectKey);
    Path dest = resolveObject(destKey);
    Files.createDirectories(dest.getParent());
    try {
      Files.move(source, dest, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    } catch (java.nio.file.AtomicMoveNotSupportedException e) {
      Files.move(source, dest, StandardCopyOption.REPLACE_EXISTING);
    }
    return toGcsUri(destKey);
  }

  @Override
  public List<String> listObjectKeys(String prefix, String suffix) throws Exception {
    Path root = storageProperties.gcsLocalPath().resolve(gcsProperties.bucketOrDefault()).normalize();
    if (!Files.isDirectory(root)) {
      return List.of();
    }
    String pref = prefix == null ? "" : stripLeadingSlash(prefix);
    String suf = suffix == null ? "" : suffix;
    List<String> out = new ArrayList<>();
    try (Stream<Path> walk = Files.walk(root)) {
      walk.filter(Files::isRegularFile)
          .forEach(
              p -> {
                String rel = root.relativize(p).toString().replace('\\', '/');
                if (!pref.isEmpty() && !rel.startsWith(pref)) {
                  return;
                }
                if (!suf.isEmpty() && !rel.toLowerCase(Locale.ROOT).endsWith(suf.toLowerCase(Locale.ROOT))) {
                  return;
                }
                out.add(rel);
              });
    }
    return out;
  }

  @Override
  public String toGcsUri(String objectPath) {
    return "gs://" + gcsProperties.bucketOrDefault() + "/" + stripLeadingSlash(objectPath);
  }

  @Override
  public String bucket() {
    return gcsProperties.bucketOrDefault();
  }

  private Path resolveUri(String gcsUri) {
    String prefix = "gs://" + gcsProperties.bucketOrDefault() + "/";
    if (!gcsUri.startsWith("gs://")) {
      throw new IllegalArgumentException("Expected gs:// URI, got: " + gcsUri);
    }
    String objectPath;
    if (gcsUri.startsWith(prefix)) {
      objectPath = gcsUri.substring(prefix.length());
    } else {
      int slash = gcsUri.indexOf('/', 5);
      objectPath = slash > 0 ? gcsUri.substring(slash + 1) : "";
    }
    return resolveObject(objectPath);
  }

  private Path resolveObject(String objectPath) {
    return storageProperties
        .gcsLocalPath()
        .resolve(gcsProperties.bucketOrDefault())
        .resolve(objectPath)
        .normalize();
  }

  private static String stripLeadingSlash(String path) {
    if (path == null) {
      return "";
    }
    return path.startsWith("/") ? path.substring(1) : path;
  }
}
