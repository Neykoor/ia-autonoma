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

## Entrena tu propia IA
Cada persona entrena la suya en su teléfono, sin Internet y sin token de Gemini.

1. Abre la app y toca **Crear mi IA**.
2. Escribe un ejemplo por línea, con la forma `pregunta = respuesta`:

```
hola = hola, ¿cómo estás?
quién eres = soy tu asistente
adiós = hasta luego, cuídate
```

3. Toca **Entrenar** y espera a que termine. Con **Detener** puedes parar antes.
4. Escribe en **Habla con tu modelo** y toca **Preguntar**.
5. Para mejorarla, agrega ejemplos y vuelve a entrenar.

### Compartir
- **Exportar modelo** guarda tu IA en `mi-ia.nova`.
- **Importar modelo** carga un archivo `.nova`.
- **Importar nova.bin** carga un modelo entrenado en Google Colab y convertido a ese formato.
- **Borrar modelo** elimina los modelos guardados en la app.

Es un modelo muy pequeño: imita tus ejemplos y con preguntas distintas puede responder cosas sin sentido. Si marcas **Usar también la memoria de Nova**, el modelo puede repetir tus conversaciones; no lo compartas en ese caso.

## Entrenar con GPU (CUDA) en Google Colab
Para un modelo más grande. Necesitas una cuenta de Google: https://colab.research.google.com

1. Abre el cuaderno de entrenamiento: https://colab.research.google.com/github/Neykoor/ia-autonoma/blob/main/colab/nova_modelo.ipynb
2. En **Entorno de ejecución**, **Cambiar tipo de entorno**, elige **GPU T4**.
3. Ejecuta las casillas en orden. En la primera puedes subir tu `memoria-ia.json` (se crea en la app con `/respaldo`) o archivos `.txt`.
4. En la casilla para platicar escribe `salir` y ejecuta la última para descargar `nova.pt`.
5. Abre el conversor: https://colab.research.google.com/github/Neykoor/ia-autonoma/blob/main/colab/convertir_nova.ipynb
6. Ejecútalo, sube `nova.pt` y descarga `nova.bin`.
7. En la app toca **Crear mi IA** y luego **Importar nova.bin**.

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
