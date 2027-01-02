package dev.miacademia.spares.part;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;

@Entity
@Table(name = "parts")
public class Part {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String code;
    private String name;
    private String supplierName;
    private BigDecimal price;
    private int stock;

    @Version
    private int version;

    protected Part() {}

    public Part(String code, String name, String supplierName, BigDecimal price, int stock) {
        this.code = code;
        this.name = name;
        this.supplierName = supplierName;
        this.price = price;
        this.stock = stock;
    }

    public void take(int units) {
        if (units > stock) throw new NotEnoughStockException(code);
        stock -= units;
    }

    public void receive(int units) {
        stock += units;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getSupplierName() {
        return supplierName;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getStock() {
        return stock;
    }
}
