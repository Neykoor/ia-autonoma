# IA Autónoma para Android

Asistente personal con memoria propia. Gemini razona y redacta; el conocimiento se guarda en el teléfono.

## Módulos
- `app`: interfaz, voz, navegador, ajustes y tareas periódicas
- `core`: contrato `Brain` y utilidades
- `memory`: SQLite con búsqueda de texto FTS4
- `brain`: cliente de Gemini
- `research`: modelo de las fuentes investigadas
- `control`: servicio de accesibilidad
- `sandbox`: ejecución aislada de JavaScript

## Compilar
Sube todo a GitHub, incluida la carpeta `.github`. En la pestaña Actions descarga el artefacto `apk`.

`app/debug.p12` es una firma solo para pruebas. No publiques APK firmados con ella.

## Uso
Pon tu token de Gemini en Ajustes. Para conversar escribe normal o pulsa "Hablar". "Voz" activa la lectura de respuestas.

Sin token o sin Internet solo muestra lo que tenga guardado sobre la pregunta.

### Memoria
- `/recuerda dato`, `/olvida palabra`, `/fuentes tema`
- `/respaldo`, `/restaurar`: copia en JSON sin cifrar, sin el token

### Internet
- `/investiga tema`: busca en DuckDuckGo con el navegador de la app, guarda las páginas y las resume
- `/lee https://...`: abre una página y la guarda
- `/vigila tema`: cada 12 horas aproximadamente te avisa para investigarlo
- `/dejar tema`

### Gemini
- `/profesor pregunta`: guarda la respuesta como conocimiento
- `/consumo`, `/limite 50`

### Teléfono
Activa "Control de Mi IA" en Ajustes > Accesibilidad. Cada orden pide confirmación.

- `/abrir app`, `/inicio`, `/atras`
- `/pantalla`, `/tocar texto`, `/escribir texto`, `/subir`, `/bajar`
- `/registro`

### Código
- `/programa tarea`: escribe JavaScript, lo confirmas y se ejecuta, con hasta 3 intentos
- `/js código`

El código corre aislado, sin red ni acceso a archivos, con un límite de 10 segundos. Requiere Android System WebView actualizado.

## Estado
El proyecto aún no se ha compilado ni probado en un teléfono.
