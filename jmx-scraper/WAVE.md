# Wave multi-target JMX scraper

The Wave scraper runs multiple JMX targets in one process, each with its own
OpenTelemetry SDK and resource. It watches a properties file and reconciles
target changes without restarting the process.

From the fork root, build and test with:

```bash
./gradlew :jmx-scraper:waveShadowJar
./gradlew :jmx-scraper:test --tests 'com.cxwave.jmxscraper.multi.*'
java -jar jmx-scraper/build/libs/wave-jmx-scraper.jar -config targets.properties
```

The build requires JDK 21; the resulting JAR runs on Java 17. The normal upstream
`shadowJar` remains the single-target scraper.

Example `targets.properties`:

```properties
otel.jmx.targets = app1, app2
otel.metrics.exporter = otlp
otel.exporter.otlp.endpoint = http://localhost:4317
otel.metric.export.interval = 30s
otel.jmx.targets.app1.otel.jmx.service.url = service:jmx:rmi:///jndi/rmi://host-a:9010/jmxrmi
otel.jmx.targets.app1.otel.jmx.target.system = jvm,tomcat
otel.jmx.targets.app2.otel.jmx.service.url = service:jmx:rmi:///jndi/rmi://host-b:9010/jmxrmi
otel.jmx.targets.app2.otel.jmx.target.system = jvm
```

Global properties are inherited by each target; per-target properties override
them. If `otel.jmx.targets` is absent, the configuration describes one target.
The Wave scraper defaults `otel.jmx.target.source` to `legacy` to preserve its
metric names; an explicit value overrides the default.
