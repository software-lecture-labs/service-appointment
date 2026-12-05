package com.dgs.servis.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Saat dışarıdan verilir ({@code OffsetDateTime.now()} yerine enjekte edilen {@link Clock}): testlerde sabit bir
 * saat verilerek kapanış ve fatura zamanları tekrarlanabilir biçimde doğrulanabilir.
 */
@Configuration
public class ZamanConfig {

	@Bean
	public Clock clock() {
		return Clock.systemUTC();
	}

}
