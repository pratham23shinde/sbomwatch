package dev.sbomwatch.advisory.catalogue;

import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sbomwatch.advisory.model.Advisory;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Set;

/** Loads the bundled sample snapshot at startup. A record that fails validation stops the start. */
@Component
public class SeedLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedLoader.class);

    private final AdvisoryCatalogue catalogue;
    private final Validator validator;
    private final Resource seed;
    private final ObjectMapper mapper;

    public SeedLoader(AdvisoryCatalogue catalogue, Validator validator,
                      @Value("classpath:advisories/seed.json") Resource seed) {
        this.catalogue = catalogue;
        this.validator = validator;
        this.seed = seed;
        this.mapper = new ObjectMapper().findAndRegisterModules();
        this.mapper.getFactory().setStreamReadConstraints(StreamReadConstraints.builder()
                .maxDocumentLength(1_000_000).maxNestingDepth(32).build());
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        int loaded = load(seed.getInputStream());
        log.info("Loaded {} advisories from the bundled snapshot", loaded);
    }

    public int load(InputStream json) throws IOException {
        try (InputStream in = json) {
            List<Advisory> advisories = mapper.readValue(in, mapper.getTypeFactory()
                    .constructCollectionType(List.class, Advisory.class));
            for (Advisory advisory : advisories) {
                Set<ConstraintViolation<Advisory>> violations = validator.validate(advisory);
                if (!violations.isEmpty()) {
                    throw new IllegalStateException("Bundled advisory " + advisory.id() + " is invalid: "
                            + violations.iterator().next().getMessage());
                }
                catalogue.add(advisory);
            }
            return advisories.size();
        }
    }
}
