/** Crea un fichero de partes grande: java datos/GenerarAnual.java 20000 > target/partes-anual.csv */
void main(String[] args) {
    int rows = Integer.parseInt(args[0]);
    IO.println("id;cliente;sede;inicio;minutos;tipo");
    for (int i = 0; i < rows; i++) {
        IO.println("P-%07d;12;Centro;2026-%02d-10T08:00:00Z;30;NORMAL".formatted(i, 1 + i % 12));
    }
}
