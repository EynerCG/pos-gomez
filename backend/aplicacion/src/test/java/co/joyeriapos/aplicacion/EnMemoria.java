package co.joyeriapos.aplicacion;

import co.joyeriapos.aplicacion.puertos.PiezaRepositorio;
import co.joyeriapos.aplicacion.puertos.TarifaRepositorio;
import co.joyeriapos.aplicacion.puertos.VentaRepositorio;
import co.joyeriapos.dominio.inventario.Pieza;
import co.joyeriapos.dominio.metales.MetalBase;
import co.joyeriapos.dominio.metales.Tarifa;
import co.joyeriapos.dominio.ventas.Venta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Adaptadores falsos en memoria: los casos de uso se prueban sin base de datos ni Spring. */
public final class EnMemoria {

    private EnMemoria() {
    }

    public static final class Piezas implements PiezaRepositorio {
        private final Map<UUID, Pieza> datos = new LinkedHashMap<>();

        public Optional<Pieza> porId(UUID id) { return Optional.ofNullable(datos.get(id)); }

        public Optional<Pieza> porCodigo(String codigo) {
            return datos.values().stream().filter(p -> p.codigoBarras().equals(codigo)).findFirst();
        }

        public List<Pieza> todas() { return new ArrayList<>(datos.values()); }

        public void guardar(Pieza pieza) { datos.put(pieza.id(), pieza); }
    }

    public static final class Tarifas implements TarifaRepositorio {
        private final List<Tarifa> datos = new ArrayList<>();

        public Optional<Tarifa> vigente(MetalBase metal) {
            return datos.stream().filter(t -> t.metal() == metal).max(Comparator.comparing(Tarifa::vigenteDesde));
        }

        public List<Tarifa> vigentes() {
            List<Tarifa> resultado = new ArrayList<>();
            for (MetalBase metal : MetalBase.values()) {
                vigente(metal).ifPresent(resultado::add);
            }
            return resultado;
        }

        public boolean existe(UUID id) { return datos.stream().anyMatch(t -> t.id().equals(id)); }

        public void guardar(Tarifa tarifa) { datos.add(tarifa); }
    }

    public static final class Ventas implements VentaRepositorio {
        private final Map<UUID, Venta> datos = new LinkedHashMap<>();

        public Optional<Venta> porId(UUID id) { return Optional.ofNullable(datos.get(id)); }

        public Optional<Venta> porClave(UUID clave) {
            return datos.values().stream().filter(v -> v.claveIdempotencia().equals(clave)).findFirst();
        }

        public List<Venta> recientes(int cantidad) { return datos.values().stream().limit(cantidad).toList(); }

        public void guardar(Venta venta) { datos.put(venta.id(), venta); }

        public int cantidad() { return datos.size(); }
    }
}
