package edu.scnu.campuswall.test;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.context.annotation.ClassPathBeanDefinitionScanner;
import org.springframework.core.env.StandardEnvironment;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.*;

class BeanAssemblyTest {
    @Test
    void localAndProductionRegisterTheSameApplicationComponents() {
        assertEquals(components("local"), components("prod"));
    }

    @Test
    void productionIncludesRealAdaptersAndSearchWorkflow() {
        Set<String> production = components("prod");
        String infrastructure = "edu.scnu.campuswall.infrastructure.";
        assertTrue(production.contains(infrastructure + "adapter.repository.MysqlPostRepository"));
        assertTrue(production.contains(infrastructure + "adapter.repository.MysqlProfileRepository"));
        assertTrue(production.contains(infrastructure + "adapter.port.MinioMediaStoragePort"));
        assertTrue(production.contains(infrastructure + "adapter.port.ElasticsearchPostPort"));
        assertTrue(production.contains("edu.scnu.campuswall.domain.post.service.impl.PostQueryServiceImpl"));
        assertTrue(production.contains("edu.scnu.campuswall.domain.post.service.impl.PostSearchSyncServiceImpl"));
        assertTrue(production.contains("edu.scnu.campuswall.trigger.job.PostSearchSyncJob"));
    }

    private static Set<String> components(String profile) {
        DefaultListableBeanFactory registry = new DefaultListableBeanFactory();
        StandardEnvironment environment = new StandardEnvironment();
        environment.setActiveProfiles(profile);
        ClassPathBeanDefinitionScanner scanner = new ClassPathBeanDefinitionScanner(registry);
        scanner.setEnvironment(environment);
        scanner.scan("edu.scnu.campuswall.domain", "edu.scnu.campuswall.cases",
                "edu.scnu.campuswall.infrastructure", "edu.scnu.campuswall.trigger");
        return Arrays.stream(registry.getBeanDefinitionNames())
                .map((String name) -> registry.getBeanDefinition(name).getBeanClassName())
                .filter((String name) -> name != null && name.startsWith("edu.scnu.campuswall."))
                .collect(Collectors.toSet());
    }
}
