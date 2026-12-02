package com.cockroachlabs.petclinic;

import java.io.IOException;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.net.InetSocketAddress;
import java.net.Socket;

import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Runs a test class only when the local 9-node cluster ({@code ./cluster.sh up}) is
 * reachable, so {@code ./gradlew build} still works without it.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@ExtendWith(EnabledIfClusterRunning.Condition.class)
public @interface EnabledIfClusterRunning {

	class Condition implements ExecutionCondition {

		@Override
		public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
			try (Socket socket = new Socket()) {
				socket.connect(new InetSocketAddress("localhost", 26257), 500);
				return ConditionEvaluationResult.enabled("CockroachDB cluster is running");
			}
			catch (IOException ex) {
				return ConditionEvaluationResult
					.disabled("CockroachDB cluster not running; start it with ./cluster.sh up");
			}
		}

	}

}
