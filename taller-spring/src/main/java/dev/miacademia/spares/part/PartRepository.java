package dev.miacademia.spares.part;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PartRepository extends JpaRepository<Part, Long> {

    Optional<Part> findByCode(String code);

    List<Part> findTop50ByOrderByCode();
}
