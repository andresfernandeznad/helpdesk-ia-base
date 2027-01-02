package dev.miacademia.routes;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class RouteService {

    private static final Map<String, Set<DayOfWeek>> DAYS = Map.of(
            "norte", Set.of(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY),
            "sierra", Set.of(DayOfWeek.WEDNESDAY));

    @Autowired
    private HolidayClient holidays;

    public Optional<Route> find(String zone, LocalDate from) {
        var days = DAYS.get(zone);
        if (days == null) {
            return Optional.empty();
        }
        var closed = holidays.of(from.getYear());
        List<LocalDate> next = Stream.iterate(from, day -> day.plusDays(1))
                .filter(day -> days.contains(day.getDayOfWeek()) && !closed.contains(day))
                .limit(3)
                .toList();
        boolean mountain = zone.equals("sierra");
        return Optional.of(new Route(zone, next, LocalTime.of(17, 30),
                mountain ? new BigDecimal("3.5") : BigDecimal.ZERO,
                mountain ? "Con nieve, al día siguiente" : null));
    }
}
