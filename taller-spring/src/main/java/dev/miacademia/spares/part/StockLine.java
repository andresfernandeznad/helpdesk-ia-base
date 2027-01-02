package dev.miacademia.spares.part;

/** One line of the file of the truck: "code;units". */
record StockLine(int number, String code, int units) {

    static StockLine parse(int number, String text) throws ImportException {
        var cells = text.split(";");
        if (cells.length != 2) throw new ImportException(number, "Se esperaba «código;unidades»");
        try {
            int units = Integer.parseInt(cells[1].trim());
            if (units <= 0) throw new ImportException(number, "Las unidades tienen que ser más de cero");
            return new StockLine(number, cells[0].trim(), units);
        } catch (NumberFormatException e) {
            throw new ImportException(number, "«" + cells[1].trim() + "» no es un número");
        }
    }
}
