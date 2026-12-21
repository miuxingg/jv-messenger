package io.github.miuxingg.jv_messenger;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class JvMessengerApplication {

	public static void main(String[] args) {
		SpringApplication.run(JvMessengerApplication.class, args);
	}

}
