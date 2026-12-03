/*
 * Copyright The OpenTelemetry Authors
 * SPDX-License-Identifier: Apache-2.0
 */

package com.cxwave.jmxscraper.multi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;
import javax.management.remote.JMXConnectorServer;
import javax.management.remote.JMXConnectorServerFactory;
import javax.management.remote.JMXServiceURL;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WaveJarTest {
  @TempDir Path directory;

  @Test
  void runsMultiTargetConnectionTestFromPackagedJar() throws Exception {
    String jarPath = System.getProperty("wave.shadow.jar.path");
    try (JarFile jar = new JarFile(jarPath)) {
      assertEquals(
          "com.cxwave.jmxscraper.multi.MultiTargetJmxScraper",
          jar.getManifest().getMainAttributes().getValue("Main-Class"));
      assertNotNull(jar.getEntry("jvm.yaml"));
      assertNotNull(
          jar.getEntry(
              "META-INF/services/io.opentelemetry.sdk.autoconfigure.spi.metrics.ConfigurableMetricExporterProvider"));
    }

    JMXConnectorServer server =
        JMXConnectorServerFactory.newJMXConnectorServer(
            new JMXServiceURL("service:jmx:rmi://localhost:0"),
            null,
            ManagementFactory.getPlatformMBeanServer());
    server.start();
    try {
      String url = server.getAddress().toString();
      Path config = directory.resolve("targets.properties");
      Files.write(
          config,
          ("otel.jmx.targets=one,two\n"
                  + "otel.metrics.exporter=otlp\n"
                  + "otel.metric.export.interval=1h\n"
                  + "otel.jmx.target.system=jvm\n"
                  + "otel.jmx.targets.one.otel.jmx.service.url="
                  + url
                  + "\notel.jmx.targets.two.otel.jmx.service.url="
                  + url
                  + "\n")
              .getBytes(StandardCharsets.UTF_8));
      Path output = directory.resolve("output.log");
      Process process =
          new ProcessBuilder(
                  new File(System.getProperty("java.home"), "bin/java").getAbsolutePath(),
                  "-jar",
                  jarPath,
                  "-test",
                  "-config",
                  config.toString())
              .redirectErrorStream(true)
              .redirectOutput(output.toFile())
              .start();
      try {
        assertTrue(process.waitFor(30, TimeUnit.SECONDS), "scraper did not exit");
        String logs = new String(Files.readAllBytes(output), StandardCharsets.UTF_8);
        assertEquals(0, process.exitValue(), logs);
        assertTrue(logs.contains("[one] connection test OK"), logs);
        assertTrue(logs.contains("[two] connection test OK"), logs);
      } finally {
        process.destroyForcibly();
      }
    } finally {
      server.stop();
    }
  }
}
