package com.cockroachlabs.petclinic.system;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.support.SQLStateSQLExceptionTranslator;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaDialect;

/**
 * Makes serialization failures retryable under JPA.
 * <p>
 * Out of the box, Hibernate reports CockroachDB's {@code 40001} ("restart transaction")
 * as a generic {@code JpaSystemException}. The starter's {@code @CockroachDB} retry loop
 * only retries {@code TransientDataAccessException}, so contended bookings would fail
 * instead of retrying. Translating by SQLSTATE maps {@code 40001} to a transient
 * exception the starter recognizes.
 */
@Configuration(proxyBeanMethods = false)
class SqlStateTranslationConfig {

	@Bean
	static BeanPostProcessor sqlStateJpaDialect() {
		return new BeanPostProcessor() {
			@Override
			public Object postProcessAfterInitialization(Object bean, String beanName) {
				if (bean instanceof LocalContainerEntityManagerFactoryBean emf
						&& emf.getJpaDialect() instanceof HibernateJpaDialect dialect) {
					dialect.setJdbcExceptionTranslator(new SQLStateSQLExceptionTranslator());
				}
				return bean;
			}
		};
	}

}
