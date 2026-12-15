package fr.eletutour.station.rubra;

/** Les quatre caps du rover, dans le sens des aiguilles d'une montre. */
public enum Cap {
    N(0, 1), E(1, 0), S(0, -1), O(-1, 0);

    final int dx;
    final int dy;

    Cap(int dx, int dy) {
        this.dx = dx;
        this.dy = dy;
    }

    Cap droite() {
        return values()[(ordinal() + 1) % 4];
    }

    Cap gauche() {
        return values()[(ordinal() + 3) % 4];
    }
}
