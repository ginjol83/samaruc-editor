package com.retroeditor.service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.Optional;

/**
 * Historial para ir atras y adelante (Alt+Izquierda / Alt+Derecha) entre los
 * sitios del codigo por los que se ha pasado: antes de cada salto (ir a la
 * definicion, a una linea, a otro fichero...) se guarda donde estaba el cursor.
 *
 * @param <L> tipo de la posicion (fichero y desplazamiento)
 */
public final class NavigationHistory<L> {

    /** Posiciones que se recuerdan como maximo en cada sentido. */
    public static final int MAX_ENTRIES = 100;

    private final Deque<L> back = new ArrayDeque<>();
    private final Deque<L> forward = new ArrayDeque<>();

    /**
     * Guarda {@code from} como sitio al que volver antes de un salto. Borra el
     * historial hacia adelante, como en un navegador.
     */
    public void record(L from) {
        if (from == null) return;
        if (!Objects.equals(back.peekLast(), from)) {
            back.addLast(from);
            while (back.size() > MAX_ENTRIES) back.removeFirst();
        }
        forward.clear();
    }

    /** Sitio anterior; {@code current} pasa a la pila de adelante. */
    public Optional<L> back(L current) {
        return move(back, forward, current);
    }

    /** Sitio siguiente tras haber ido atras; {@code current} pasa a la pila de atras. */
    public Optional<L> forward(L current) {
        return move(forward, back, current);
    }

    public boolean canGoBack() {
        return !back.isEmpty();
    }

    public boolean canGoForward() {
        return !forward.isEmpty();
    }

    private Optional<L> move(Deque<L> from, Deque<L> to, L current) {
        L target = from.pollLast();
        while (target != null && Objects.equals(target, current)) {
            target = from.pollLast();
        }
        if (target == null) return Optional.empty();
        if (current != null) {
            to.addLast(current);
            while (to.size() > MAX_ENTRIES) to.removeFirst();
        }
        return Optional.of(target);
    }
}
