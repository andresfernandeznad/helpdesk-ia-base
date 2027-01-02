package dev.miacademia.spares.order;

import java.math.BigDecimal;

/** What the customer would pay, with the discount of their agreement. */
public record Quote(BigDecimal total, int discount, BigDecimal toPay) {}
