# La ficha del taller cliente

Es de otra aplicación de la empresa. No se compila: se lee.

```java
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @LastModifiedDate private Instant touchedAt;
}

public enum Rating { NEW, GOOD, BLOCKED }

@Entity
@Table(name = "garages")
@SQLRestriction("closed = false")
public class Garage extends BaseRecord {
    private String name;
    private boolean closed;
    @Enumerated private Rating rating;
    @Convert(converter = HoursConverter.class) private OpeningHours hours;
    @Embedded
    @AttributeOverride(name = "city", column = @Column(name = "ship_town"))
    private Address shipping;
}

@Embeddable
public class Address { private String street; private String city; }

@Converter
public class HoursConverter implements AttributeConverter<OpeningHours, String> {
    public String convertToDatabaseColumn(OpeningHours h) { return h.from() + "-" + h.to(); }
    public OpeningHours convertToEntityAttribute(String s) { … }
}

public interface GarageRepository extends JpaRepository<Garage, Long> {
    @Query(value = "select * from garages where ship_town = :town", nativeQuery = true)
    List<Garage> inTown(String town);
}
```

Te piden cuatro cosas. Contesta por escrito, sin ejecutar nada:

1. Escribe el `CREATE TABLE` que esperan estas clases, con los tipos de PostgreSQL.
2. Hay que cambiar la valoración de los talleres 7, 8 y 9 a bloqueado, con SQL directo. Escríbelo entero.
3. Soporte dice que el taller 12 «no existe» en la aplicación y lo ve en la tabla. ¿Por qué? ¿Y por qué sí aparecería en una consulta con `JdbcClient`?
4. Negocio quiere una valoración nueva, `SILVER`, entre `NEW` y `GOOD`. ¿Dónde la pones y por qué?
