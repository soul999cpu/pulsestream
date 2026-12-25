package io.github.soul999cpu.pulsestream;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class PlayControllerTest {
    @Autowired
    private MockMvc api;

    private final MockHttpSession session = new MockHttpSession();

    private ResultActions submit(String body) throws Exception {
        return api.perform(post("/api/plays").session(session)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void distinguishesRetriesConflictsAndNewPlays() throws Exception {
        String play = """
                {"songName":"Waves","playId":"e7","listenerId":"alex"}
                """;
        submit(play).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("counted"));
        submit(play).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("duplicate"));
        submit(play.replace("alex", "maya")).andExpect(status().isConflict());
        submit(play.replace("e7", "e8")).andExpect(status().isOk());

        api.perform(get("/api/stats").session(session).param("songName", "Waves"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPlays").value(2))
                .andExpect(jsonPath("$.uniqueListeners").value(1));
        api.perform(get("/api/stats").param("songName", "Waves")).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "null", "{",
            "{\"songName\":\"Waves\",\"playId\":\" \",\"listenerId\":\"a\"}",
            "{\"songName\":\"Waves\",\"playId\":123,\"listenerId\":\"a\"}",
            "{\"songName\":\"Waves\",\"playId\":\"x\",\"listenerId\":true}",
            "{\"songName\":\"Waves\",\"playId\":\"x\",\"listenerId\":\"a\",\"extra\":1}"})
    void rejectsInvalidPayloadsBeforeCounting(String input) throws Exception {
        submit(input).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").exists());
        api.perform(get("/api/stats").session(session).param("songName", "Waves"))
                .andExpect(status().isNotFound());
    }

    @Test
    void reportsTheActiveBackend() throws Exception {
        api.perform(get("/api/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("demo"));
    }
}
