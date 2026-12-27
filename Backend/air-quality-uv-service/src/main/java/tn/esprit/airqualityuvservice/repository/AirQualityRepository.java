package tn.esprit.airqualityuvservice.repository;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.domain.WritePrecision;
import com.influxdb.client.write.Point;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;
import com.influxdb.query.FluxTable;
import com.influxdb.query.FluxRecord;
import java.util.List;
import java.util.Optional;
import java.util.ArrayList;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Set;

@Repository
public class AirQualityRepository {

    private final InfluxDBClient client;

    @Value("${influxdb.bucket:air_quality_uv}")
    private String bucket = "air_quality_uv";

    @Value("${influxdb.org:skycast}")
    private String org = "skycast";

    public AirQualityRepository(InfluxDBClient client) {
        this.client = client;
    }

    public void save(ReleveAirQualityUV releve) {

        // Créer le point InfluxDB avec son identité :
        // mesure, ville et date.
        Point point = Point.measurement("air_quality")
                .addTag("villeId", releve.getVilleId().toString())
                .addField("source", releve.getSource())
                .time(releve.getTimestamp(), WritePrecision.NS);

        // Ajouter chaque indicateur seulement s'il est disponible.
        if (releve.getUsAqi() != null) {
            point.addField("usAqi", releve.getUsAqi());
        }

        if (releve.getPm25() != null) {
            point.addField("pm25", releve.getPm25());
        }

        if (releve.getPm10() != null) {
            point.addField("pm10", releve.getPm10());
        }

        if (releve.getUvIndex() != null) {
            point.addField("uvIndex", releve.getUvIndex());
        }

        // Écrire le point dans InfluxDB.
        client.getWriteApiBlocking().writePoint(point);
    }

    public void saveHistorical(ReleveAirQualityUV releve) {

        Point point = Point.measurement("air_quality_history")
                .addTag("villeId", releve.getVilleId().toString())
                .addField("source", releve.getSource())
                .time(releve.getTimestamp(), WritePrecision.NS);

        if (releve.getUsAqi() != null) {
            point.addField("usAqi", releve.getUsAqi());
        }

        if (releve.getPm25() != null) {
            point.addField("pm25", releve.getPm25());
        }

        if (releve.getPm10() != null) {
            point.addField("pm10", releve.getPm10());
        }

        if (releve.getUvIndex() != null) {
            point.addField("uvIndex", releve.getUvIndex());
        }

        client.getWriteApiBlocking().writePoint(point);
    }

    public Optional<ReleveAirQualityUV> findLatestByVilleId(
            Long villeId) {

        String flux = """
            from(bucket: "%s")
              |> range(start: -30d)
              |> filter(fn: (r) =>
                  r._measurement == "air_quality")
              |> filter(fn: (r) =>
                  r.villeId == "%d")
              |> pivot(
                  rowKey: ["_time"],
                  columnKey: ["_field"],
                  valueColumn: "_value")
              |> group()
              |> sort(columns: ["_time"], desc: true)
              |> limit(n: 1)
            """.formatted(bucket, villeId);

        List<FluxTable> tables = client.getQueryApi().query(flux);

        for (FluxTable table : tables) {
            for (FluxRecord record : table.getRecords()) {

                return Optional.of(
                        ReleveAirQualityUV.builder()
                                .villeId(villeId)
                                .timestamp(record.getTime())
                                .usAqi(toInteger(record.getValueByKey("usAqi")))
                                .pm25(toDouble(record.getValueByKey("pm25")))
                                .pm10(toDouble(record.getValueByKey("pm10")))
                                .uvIndex(toDouble(record.getValueByKey("uvIndex")))
                                .source((String) record.getValueByKey("source"))
                                .build()
                );
            }
        }

        return Optional.empty();
    }

    private Integer toInteger(Object value) {
        return value == null ? null : ((Number) value).intValue();
    }

    private Double toDouble(Object value) {
        return value == null ? null : ((Number) value).doubleValue();
    }

    public List<ReleveAirQualityUV> findHistoryByVilleId(
            Long villeId, int hours) {

        if (hours <= 0 || hours > 720) {
            throw new IllegalArgumentException(
                    "La periode doit etre comprise entre 1 et 720 heures."
            );
        }

        String flux = """
            from(bucket: "%s")
              |> range(start: -%dh)
              |> filter(fn: (r) =>
                  r._measurement == "air_quality")
              |> filter(fn: (r) =>
                  r.villeId == "%d")
              |> pivot(
                  rowKey: ["_time"],
                  columnKey: ["_field"],
                  valueColumn: "_value")
              |> group()
              |> sort(columns: ["_time"], desc: false)
            """.formatted(bucket, hours, villeId);

        List<FluxTable> tables = client.getQueryApi().query(flux);

        List<ReleveAirQualityUV> historique = new ArrayList<>();

        for (FluxTable table : tables) {
            for (FluxRecord record : table.getRecords()) {

                ReleveAirQualityUV releve =
                        ReleveAirQualityUV.builder()
                                .villeId(villeId)
                                .timestamp(record.getTime())
                                .usAqi(toInteger(record.getValueByKey("usAqi")))
                                .pm25(toDouble(record.getValueByKey("pm25")))
                                .pm10(toDouble(record.getValueByKey("pm10")))
                                .uvIndex(toDouble(record.getValueByKey("uvIndex")))
                                .source((String) record.getValueByKey("source"))
                                .build();

                historique.add(releve);
            }
        }

        return historique;
    }
    public List<ReleveAirQualityUV> findImportedHistoryByVilleId(
            Long villeId, int hours) {

        if (hours <= 0 || hours > 720) {
            throw new IllegalArgumentException(
                    "La période doit être comprise entre 1 et 720 heures."
            );
        }

        String flux = """
        from(bucket: "%s")
          |> range(start: -%dh)
          |> filter(fn: (r) =>
              r._measurement == "air_quality_history")
          |> filter(fn: (r) =>
              r.villeId == "%d")
          |> pivot(
              rowKey: ["_time"],
              columnKey: ["_field"],
              valueColumn: "_value")
          |> group()
          |> sort(columns: ["_time"], desc: false)
        """.formatted(bucket, hours, villeId);

        List<FluxTable> tables = client.getQueryApi().query(flux);
        List<ReleveAirQualityUV> historique = new ArrayList<>();

        for (FluxTable table : tables) {
            for (FluxRecord record : table.getRecords()) {

                ReleveAirQualityUV releve = ReleveAirQualityUV.builder()
                        .villeId(villeId)
                        .timestamp(record.getTime())
                        .usAqi(toInteger(record.getValueByKey("usAqi")))
                        .pm25(toDouble(record.getValueByKey("pm25")))
                        .pm10(toDouble(record.getValueByKey("pm10")))
                        .uvIndex(toDouble(record.getValueByKey("uvIndex")))
                        .source((String) record.getValueByKey("source"))
                        .build();

                historique.add(releve);
            }
        }

        return historique;
    }

    public List<ReleveAirQualityUV> findImportedHistory(
            Long villeId, int hours) {

        if (hours <= 0 || hours > 720) {
            throw new IllegalArgumentException(
                    "La periode doit etre comprise entre 1 et 720 heures."
            );
        }

        String flux = """
        from(bucket: "%s")
          |> range(start: -%dh)
          |> filter(fn: (r) =>
              r._measurement == "air_quality_history")
          |> filter(fn: (r) =>
              r.villeId == "%d")
          |> pivot(
              rowKey: ["_time"],
              columnKey: ["_field"],
              valueColumn: "_value")
          |> group()
          |> sort(columns: ["_time"], desc: false)
        """.formatted(bucket, hours, villeId);

        List<FluxTable> tables = client.getQueryApi().query(flux);
        List<ReleveAirQualityUV> historique = new ArrayList<>();

        for (FluxTable table : tables) {
            for (FluxRecord record : table.getRecords()) {

                ReleveAirQualityUV releve = ReleveAirQualityUV.builder()
                        .villeId(villeId)
                        .timestamp(record.getTime())
                        .usAqi(toInteger(record.getValueByKey("usAqi")))
                        .pm25(toDouble(record.getValueByKey("pm25")))
                        .pm10(toDouble(record.getValueByKey("pm10")))
                        .uvIndex(toDouble(record.getValueByKey("uvIndex")))
                        .source((String) record.getValueByKey("source"))
                        .build();

                historique.add(releve);
            }
        }

        return historique;
    }

    public void update(ReleveAirQualityUV releve) {
        save(releve);
    }

    public void delete(Long villeId, Instant timestamp) {

        OffsetDateTime start =
                timestamp.atOffset(ZoneOffset.UTC);

        OffsetDateTime stop =
                timestamp.plusNanos(1).atOffset(ZoneOffset.UTC);

        String predicate =
                "_measurement=\"air_quality\" AND villeId=\""
                        + villeId + "\"";

        client.getDeleteApi().delete(
                start,
                stop,
                predicate,
                bucket,
                org
        );
    }

    public Optional<Double> calculateAverageAqi(Long villeId) {

        String flux = """
            from(bucket: "%s")
              |> range(start: -24h)
              |> filter(fn: (r) =>
                  r._measurement == "air_quality")
              |> filter(fn: (r) =>
                  r.villeId == "%d")
              |> filter(fn: (r) =>
                  r._field == "usAqi")
              |> group()
              |> mean()
            """.formatted(bucket, villeId);

        List<FluxTable> tables = client.getQueryApi().query(flux);

        for (FluxTable table : tables) {
            for (FluxRecord record : table.getRecords()) {

                return Optional.ofNullable(
                        toDouble(record.getValue())
                );
            }
        }

        return Optional.empty();
    }

    public void markAsDeleted(Long villeId, Instant timestamp) {

        Point point = Point.measurement("air_quality_deleted")
                .addTag("villeId", villeId.toString())
                .addField("deleted", true)
                .time(timestamp, WritePrecision.NS);

        client.getWriteApiBlocking().writePoint(point);
    }

    public boolean hasRecentHistoryImport(Long villeId) {

        String flux = """
        from(bucket: "%s")
          |> range(start: -24h)
          |> filter(fn: (r) =>
              r._measurement == "air_quality_import_status")
          |> filter(fn: (r) =>
              r.villeId == "%d")
          |> filter(fn: (r) =>
              r._field == "completed" and r._value == true)
          |> limit(n: 1)
        """.formatted(bucket, villeId);

        List<FluxTable> tables = client.getQueryApi().query(flux);

        for (FluxTable table : tables) {
            if (!table.getRecords().isEmpty()) {
                return true;
            }
        }

        return false;
    }

    public void markHistoryImportCompleted(Long villeId) {

        Point point = Point.measurement("air_quality_import_status")
                .addTag("villeId", villeId.toString())
                .addField("completed", true)
                .time(Instant.now(), WritePrecision.NS);

        client.getWriteApiBlocking().writePoint(point);
    }

    public void markAsRestored(Long villeId, Instant timestamp) {

        Point point = Point.measurement("air_quality_deleted")
                .addTag("villeId", villeId.toString())
                .addField("deleted", false)
                .time(timestamp, WritePrecision.NS);

        client.getWriteApiBlocking().writePoint(point);
    }

    public Set<Instant> findDeletedTimestamps(Long villeId, int hours) {

        if (hours <= 0 || hours > 720) {
            throw new IllegalArgumentException(
                    "La période doit être comprise entre 1 et 720 heures."
            );
        }

        String flux = """
        from(bucket: "%s")
          |> range(start: -%dh)
          |> filter(fn: (r) =>
              r._measurement == "air_quality_deleted")
          |> filter(fn: (r) =>
              r.villeId == "%d")
          |> filter(fn: (r) =>
              r._field == "deleted" and r._value == true)
        """.formatted(bucket, hours, villeId);

        List<FluxTable> tables = client.getQueryApi().query(flux);
        Set<Instant> timestamps = new HashSet<>();

        for (FluxTable table : tables) {
            for (FluxRecord record : table.getRecords()) {
                if (record.getTime() != null) {
                    timestamps.add(record.getTime());
                }
            }
        }

        return timestamps;
    }

    public boolean isDeleted(Long villeId, Instant timestamp) {

        String flux = """
        from(bucket: "%s")
          |> range(
              start: time(v: "%s"),
              stop: time(v: "%s"))
          |> filter(fn: (r) =>
              r._measurement == "air_quality_deleted")
          |> filter(fn: (r) =>
              r.villeId == "%d")
          |> filter(fn: (r) =>
              r._field == "deleted" and r._value == true)
          |> limit(n: 1)
        """.formatted(
                bucket,
                timestamp,
                timestamp.plusNanos(1),
                villeId
        );

        List<FluxTable> tables = client.getQueryApi().query(flux);

        for (FluxTable table : tables) {
            if (!table.getRecords().isEmpty()) {
                return true;
            }
        }

        return false;
    }
    

    public Optional<ReleveAirQualityUV> findByVilleIdAndTimestamp(
            Long villeId, Instant timestamp) {

        String flux = """
            from(bucket: "%s")
              |> range(
                  start: time(v: "%s"),
                  stop: time(v: "%s"))
              |> filter(fn: (r) =>
                  r._measurement == "air_quality")
              |> filter(fn: (r) =>
                  r.villeId == "%d")
              |> pivot(
                  rowKey: ["_time"],
                  columnKey: ["_field"],
                  valueColumn: "_value")
            """.formatted(
                bucket,
                timestamp,
                timestamp.plusNanos(1),
                villeId
        );

        List<FluxTable> tables = client.getQueryApi().query(flux);

        for (FluxTable table : tables) {
            for (FluxRecord record : table.getRecords()) {

                return Optional.of(
                        ReleveAirQualityUV.builder()
                                .villeId(villeId)
                                .timestamp(record.getTime())
                                .usAqi(toInteger(record.getValueByKey("usAqi")))
                                .pm25(toDouble(record.getValueByKey("pm25")))
                                .pm10(toDouble(record.getValueByKey("pm10")))
                                .uvIndex(toDouble(record.getValueByKey("uvIndex")))
                                .source((String) record.getValueByKey("source"))
                                .build()
                );
            }
        }

        return Optional.empty();
    }

    public Optional<ReleveAirQualityUV> findImportedByVilleIdAndTimestamp(
            Long villeId, Instant timestamp) {

        String flux = """
        from(bucket: "%s")
          |> range(
              start: time(v: "%s"),
              stop: time(v: "%s"))
          |> filter(fn: (r) =>
              r._measurement == "air_quality_history")
          |> filter(fn: (r) =>
              r.villeId == "%d")
          |> pivot(
              rowKey: ["_time"],
              columnKey: ["_field"],
              valueColumn: "_value")
        """.formatted(
                bucket,
                timestamp,
                timestamp.plusNanos(1),
                villeId
        );

        List<FluxTable> tables = client.getQueryApi().query(flux);

        for (FluxTable table : tables) {
            for (FluxRecord record : table.getRecords()) {

                return Optional.of(
                        ReleveAirQualityUV.builder()
                                .villeId(villeId)
                                .timestamp(record.getTime())
                                .usAqi(toInteger(record.getValueByKey("usAqi")))
                                .pm25(toDouble(record.getValueByKey("pm25")))
                                .pm10(toDouble(record.getValueByKey("pm10")))
                                .uvIndex(toDouble(record.getValueByKey("uvIndex")))
                                .source((String) record.getValueByKey("source"))
                                .build()
                );
            }
        }

        return Optional.empty();
    }

}