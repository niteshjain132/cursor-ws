package com.nitesh.cmod.storage;

import java.io.InputStream;
import java.nio.file.Path;

/**
 * Object storage abstraction. Demo default is a local GCS layout under {@code data/gcs}; production
 * can swap to real Google Cloud Storage while keeping {@code gs://} URIs in metadata.
 */
public interface ObjectStorage {

  /** Upload bytes and return canonical {@code gs://bucket/object} URI. */
  String upload(String objectPath, Path localFile) throws Exception;

  /** Open object content by {@code gs://} URI. */
  InputStream open(String gcsUri) throws Exception;

  boolean exists(String gcsUri) throws Exception;

  String toGcsUri(String objectPath);
}
