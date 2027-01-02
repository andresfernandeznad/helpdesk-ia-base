package dev.miacademia.routes;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class RouteTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private HolidayClient holidays;

    @BeforeEach
    void easter() {
        when(holidays.of(2026)).thenReturn(List.of(LocalDate.of(2026, 4, 3)));
    }

    @Test
    void skipsHolidays() throws Exception {
        mvc.perform(get("/routes/norte").param("from", "2026-03-31"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"zone": "norte", "next_deliveries": ["2026-03-31", "2026-04-07", "2026-04-10"]}
                        """));
    }

    @Test
    void anUnknownZoneDoesNotExist() throws Exception {
        mvc.perform(get("/routes/luna")).andExpect(status().isNotFound());
    }
}
