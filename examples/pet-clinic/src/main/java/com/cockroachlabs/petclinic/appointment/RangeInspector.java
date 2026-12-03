package com.cockroachlabs.petclinic.appointment;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Shows where in the cluster a booking was decided. */
@Component
class RangeInspector {

	private final JdbcClient jdbc;

	RangeInspector(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Locality of the leaseholder for the range holding this appointment's row. */
	String leaseholderOf(Appointment appointment) {
		// SHOW RANGE ... FOR ROW does not accept placeholders. Both values come
		// from the saved entity (a crdb_internal_region and a UUID), never user input.
		return jdbc
			.sql("SELECT lease_holder_locality FROM [SHOW RANGE FROM TABLE appointments FOR ROW ('"
					+ appointment.getRegion() + "', '" + appointment.getId() + "')]")
			.query(String.class)
			.single();
	}

	String gatewayRegion() {
		return jdbc.sql("SELECT gateway_region()").query(String.class).single();
	}

}
