package ng.yoonsu.blog.sitesettings.config;

import java.util.Map;
import javax.sql.DataSource;
import ng.yoonsu.blog.sitesettings.domain.SiteSettings;
import ng.yoonsu.blog.sitesettings.service.SiteSettingsService;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.tool.schema.spi.SchemaManagementToolCoordinator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class SiteSettingsSchema implements ApplicationRunner {
    private final DataSource dataSource;
    private final String dialect;
    private final SiteSettingsService service;

    public SiteSettingsSchema(DataSource dataSource, @Value("${spring.jpa.database-platform}") String dialect,
                              SiteSettingsService service) {
        this.dataSource = dataSource;
        this.dialect = dialect;
        this.service = service;
    }

    @Override
    public void run(ApplicationArguments args) {
        try (var registry = new StandardServiceRegistryBuilder()
                .applySetting(AvailableSettings.JAKARTA_NON_JTA_DATASOURCE, dataSource)
                .applySetting(AvailableSettings.DIALECT, dialect)
                .applySetting(AvailableSettings.HBM2DDL_HALT_ON_ERROR, true)
                .build()) {
            var metadata = new MetadataSources(registry).addAnnotatedClass(SiteSettings.class).buildMetadata();
            SchemaManagementToolCoordinator.process(metadata, registry,
                    Map.of(AvailableSettings.HBM2DDL_AUTO, "update",
                            AvailableSettings.HBM2DDL_JDBC_METADATA_EXTRACTOR_STRATEGY, "individually"), null);
        }
        service.initialize();
    }
}
