package org.example.lootopiabackend;

import static org.assertj.core.api.Assertions.assertThat;

import org.example.lootopiabackend.demo.DemoDataLoader;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class LootopiaBackendApplicationTests {

    @Autowired
    private ApplicationContext context;

    @Test
    void contextLoads() {
    }

    @Test
    void demoDataIsNeverLoadedWithoutTheDemoProfile() {
        // EF-033 : le jeu de démonstration se charge par une commande explicite, jamais au démarrage normal.
        assertThat(context.getBeanNamesForType(DemoDataLoader.class)).isEmpty();
    }

}
