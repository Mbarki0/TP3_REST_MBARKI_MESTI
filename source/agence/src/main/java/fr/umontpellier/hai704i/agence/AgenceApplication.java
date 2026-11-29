package fr.umontpellier.hai704i.agence;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Service agence : serveur REST pour le comparateur, client REST des hôtels.
 *
 * <pre>
 * java -jar target/agence.jar --server.port=8201 --agence.id=atlas  --agence.marge=0.10
 * java -jar target/agence.jar --server.port=8202 --agence.id=zenith --agence.marge=0.25 \
 *      --agence.secret-hotel=demo-zenith
 * </pre>
 */
@SpringBootApplication
public class AgenceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgenceApplication.class, args);
    }
}
