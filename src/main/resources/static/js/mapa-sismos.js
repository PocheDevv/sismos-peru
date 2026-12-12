(() => {
    const peruBounds = [[-18.35, -81.35], [-0.03, -68.65]];
    const avisoNoDisponible = "El mapa no está disponible en este momento. Puedes seguir usando el resto de la aplicación.";
    const timeoutCargaTeselas = 10000;

    document.querySelectorAll(".mapa-componente").forEach((contenedor) => {
        try {
            inicializarMapa(contenedor);
        } catch (error) {
            informarFalloMapa(contenedor, "No se pudo inicializar el mapa.", error);
        }
    });

    function inicializarMapa(contenedor) {
        if (!window.L) {
            informarFalloMapa(contenedor, "La librería Leaflet no está disponible.");
            return;
        }

        const canvas = contenedor.querySelector(".mapa-canvas");
        const aviso = contenedor.querySelector(".mapa-aviso");
        const centroLatitud = Number(contenedor.dataset.centroLatitud);
        const centroLongitud = Number(contenedor.dataset.centroLongitud);
        const tieneCentro = Number.isFinite(centroLatitud) && centroLatitud >= -90 && centroLatitud <= 90
            && Number.isFinite(centroLongitud) && centroLongitud >= -180 && centroLongitud <= 180;
        const zoom = Number(contenedor.dataset.zoom);
        const mapa = window.L.map(canvas, {scrollWheelZoom: false});
        const capa = window.L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
            maxZoom: 19,
            attribution: "&copy; OpenStreetMap"
        });
        let primeraTeselaCargada = false;
        const timeoutId = window.setTimeout(() => {
            if (!primeraTeselaCargada) {
                informarFalloMapa(contenedor, "Las teselas del mapa no respondieron a tiempo.");
            }
        }, timeoutCargaTeselas);

        capa.on("tileload", () => {
            primeraTeselaCargada = true;
            window.clearTimeout(timeoutId);
        });
        capa.on("tileerror", (evento) => {
            informarFalloMapa(contenedor, "Falló la carga de una tesela del mapa.", evento);
        });
        capa.addTo(mapa);

        const marcadores = [];
        contenedor.querySelectorAll(".mapa-datos > div").forEach((dato) => {
            const latitud = Number(dato.dataset.latitud);
            const longitud = Number(dato.dataset.longitud);
            if (!Number.isFinite(latitud) || latitud < -90 || latitud > 90
                || !Number.isFinite(longitud) || longitud < -180 || longitud > 180) {
                return;
            }

            const magnitud = Number(dato.dataset.magnitud);
            const magnitudValida = Number.isFinite(magnitud);
            const textoMagnitud = magnitudValida ? `M ${magnitud.toFixed(1)}` : "M —";
            const categoria = !magnitudValida || magnitud < 4 ? "magnitud-baja"
                : magnitud < 6 ? "magnitud-media" : "magnitud-alta";
            const etiqueta = document.createElement("span");
            etiqueta.className = `marcador-etiqueta ${categoria}`;
            etiqueta.textContent = textoMagnitud;
            const icono = window.L.divIcon({
                className: "marcador-magnitud",
                html: etiqueta,
                iconSize: [66, 28],
                iconAnchor: [33, 14]
            });
            const marcador = window.L.marker([latitud, longitud], {icon: icono});
            marcador.bindPopup(crearResumen(dato.dataset, textoMagnitud));
            marcador.addTo(mapa);
            marcadores.push(marcador);
        });

        if (tieneCentro) {
            mapa.setView([centroLatitud, centroLongitud], Number.isFinite(zoom) ? zoom : 8);
        } else if (marcadores.length > 1) {
            mapa.fitBounds(window.L.featureGroup(marcadores).getBounds().pad(0.15), {maxZoom: 8});
        } else if (marcadores.length === 1) {
            mapa.setView(marcadores[0].getLatLng(), 7);
        } else {
            mapa.fitBounds(peruBounds);
        }

        aviso.textContent = marcadores.length === 0
            ? "No hay sismos con coordenadas válidas para mostrar en el mapa."
            : `${marcadores.length} marcador(es) con coordenadas válidas.`;
    }

    function informarFalloMapa(contenedor, detalle, error) {
        const aviso = contenedor.querySelector(".mapa-aviso");
        if (aviso) {
            aviso.textContent = avisoNoDisponible;
            aviso.classList.add("mapa-aviso-error");
        }

        if (error) {
            console.error(`[mapa-sismos] ${detalle}`, error);
        } else {
            console.error(`[mapa-sismos] ${detalle}`);
        }
    }

    function crearResumen(datos, textoMagnitud) {
        const resumen = document.createElement("div");
        resumen.className = "resumen-marcador";
        const titulo = document.createElement("strong");
        titulo.textContent = textoMagnitud;
        resumen.appendChild(titulo);

        [
            ["Profundidad", `${numero(datos.profundidad, 1)} km`],
            ["Fecha", datos.fecha || "No disponible"],
            ["Referencia", datos.referencia || "Sin referencia"]
        ].forEach(([etiqueta, valor]) => {
            const fila = document.createElement("p");
            const nombre = document.createElement("strong");
            nombre.textContent = `${etiqueta}: `;
            fila.append(nombre, document.createTextNode(valor));
            resumen.appendChild(fila);
        });

        if (datos.url) {
            const enlace = document.createElement("a");
            enlace.href = datos.url;
            enlace.textContent = "Abrir detalle";
            resumen.appendChild(enlace);
        }
        return resumen;
    }

    function numero(valor, decimales) {
        const resultado = Number(valor);
        return Number.isFinite(resultado) ? resultado.toFixed(decimales) : "No disponible";
    }
})();
