package com.smartmart.auth.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Where Grafana is not running (the Render deployment), GRAFANA_URL is blank:
 * administrators still get the Monitoring page, but no Grafana button that
 * would lead nowhere.
 */
@SpringBootTest(properties = "smartmart.monitoring.grafana-url=")
@AutoConfigureMockMvc
class MonitoringWithoutGrafanaTests {

    private final MockMvc mvc;

    @Autowired
    MonitoringWithoutGrafanaTests(MockMvc mvc) {
        this.mvc = mvc;
    }

    @Test
    void administratorsGetTheMonitoringPageButNoGrafanaButton() throws Exception {
        mvc.perform(get("/monitoring").with(user("a").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("System health")))
                .andExpect(content().string(containsString("Health details")))
                .andExpect(content().string(not(containsString("Open Grafana"))));
    }
}
