package dev.miacademia.routes;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class HolidayClient {

    @Autowired
    private RestTemplate restTemplate;

    @Value("${holidays.url}")
    private String url;

    public List<LocalDate> of(int year) {
        return Arrays.asList(restTemplate.getForObject(url + "/holidays/{year}", LocalDate[].class, year));
    }
}
