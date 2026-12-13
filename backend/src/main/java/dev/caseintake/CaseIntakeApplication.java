package dev.caseintake;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * One jar, two entry points:
 * <pre>
 *   java -jar case-intake.jar                      REST API for the review UI
 *   java -jar case-intake.jar pipeline [options]   extraction pipeline (see PipelineCommand)
 * </pre>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class CaseIntakeApplication {

    public static final String PIPELINE_COMMAND = "pipeline";

    public static void main(String[] args) {
        boolean pipeline = args.length > 0 && PIPELINE_COMMAND.equals(args[0]);
        SpringApplicationBuilder app = new SpringApplicationBuilder(CaseIntakeApplication.class);
        if (pipeline) {
            app.web(WebApplicationType.NONE).profiles(PIPELINE_COMMAND).logStartupInfo(false);
            System.exit(SpringApplication.exit(app.run(args)));
        }
        app.run(args);
    }
}
