# Spares API

Pedidos de recambios. Lo usan el mostrador y los talleres.

## Arrancar

```bash
docker compose up -d --wait
mvn spring-boot:run
```

Hace falta el programa de la nave en el puerto 9191.

## Pendiente

- Documentar las variables de entorno.
- Los pedidos sin confirmar se quedan para siempre.
