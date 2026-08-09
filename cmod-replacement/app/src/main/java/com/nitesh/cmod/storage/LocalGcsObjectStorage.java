package com.nitesh.cmod.storage;

import com.nitesh.cmod.config.GcsProperties;
import com.nitesh.cmod.config.StorageProperties;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local filesystem emulator that preserves {@code gs://bucket/object} URIs for demo / CI without
 * GCP credentials.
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
  public String toGcsUri(String objectPath) {
    return "gs://" + gcsProperties.bucketOrDefault() + "/" + stripLeadingSlash(objectPath);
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
      // allow any bucket in URI but store under configured local root/bucket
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
