package com.dgs.servis;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Migration'ların <b>eklenme sırasını</b> sınar. Normal testler şemayı boş veritabanında tek seferde kurar, bu
 * yüzden numara sırası bozulsa bile fark edilmez. Gerçek ortamda ise veritabanı zaten bir sürümde olur ve sonradan
 * gelen migration'lar üstüne eklenir; Flyway, en son uygulanan sürümden küçük numaralı yeni bir migration'ı reddeder.
 *
 * <p>Burada önce {@code V300}'den küçük olanlar (Gökçe {@code V1xx}, Sude {@code V2xx}), sonra kalanlar
 * ({@code V300+}) ayrı ayrı uygulanır. Böylece "sonradan eklenen migration, önceki modüllerin tablolarına
 * dayanıyor ve sıraya uyuyor" şartı doğrulanır.
 */
class FlywaySiraTest {

	private static final MigrationVersion ORTAK_ARALIK_BASI = MigrationVersion.fromVersion("300");

	@Test
	void sonradanEklenenMigrationlarOncekilerinUstuneUygulanir() {
		try (PostgreSQLContainer postgres = new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))) {
			postgres.start();

			Flyway hepsi = flyway(postgres, MigrationVersion.LATEST);
			MigrationVersion ilkAsamaSon = java.util.Arrays.stream(hepsi.info().all())
					.map(MigrationInfo::getVersion)
					.filter(v -> v.compareTo(ORTAK_ARALIK_BASI) < 0)
					.max(MigrationVersion::compareTo)
					.orElseThrow();

			flyway(postgres, ilkAsamaSon).migrate();
			hepsi.migrate();

			assertThat(hepsi.info().pending()).isEmpty();
			assertThat(hepsi.info().all())
					.allSatisfy(m -> assertThat(m.getState().isApplied()).isTrue());
		}
	}

	@Test
	void surumNumaralariTekrarEtmezVeArtanSiradadir() {
		try (PostgreSQLContainer postgres = new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))) {
			postgres.start();
			Flyway flyway = flyway(postgres, MigrationVersion.LATEST);
			flyway.migrate();

			var surumler = java.util.Arrays.stream(flyway.info().applied())
					.map(MigrationInfo::getVersion)
					.toList();

			assertThat(surumler).doesNotHaveDuplicates().isSorted();
		}
	}

	private static Flyway flyway(PostgreSQLContainer postgres, MigrationVersion hedef) {
		return Flyway.configure()
				.dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
				.locations("classpath:db/migration")
				.outOfOrder(false)
				.target(hedef)
				.load();
	}

}
