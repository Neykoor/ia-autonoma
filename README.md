# IA Autónoma para Android

## Módulos
- `app`: interfaz, ajustes y token cifrado con Android Keystore
- `core`: contrato `Brain` y utilidades
- `memory`: SQLite con búsqueda de texto FTS4
- `brain`: cliente de Gemini

- `local`: modelos `.litertlm` en el teléfono con LiteRT-LM

## Modelo local
Descarga un archivo `.litertlm` de https://huggingface.co/litert-community y pulsa "Importar modelo local". Los `.gguf` no sirven.

- `auto`: usa el local y, si falla, Gemini
- `local`: nunca llama a Gemini
- `gemini`: solo Gemini
- `/profesor pregunta`: consulta a Gemini y guarda la respuesta como conocimiento

## Investigación
- `/investiga tema`: busca en DuckDuckGo con el navegador de la app, guarda las páginas y las resume
- `/lee https://...`: lee una página y la guarda
- `/fuentes tema`: muestra lo guardado con fuente, fecha y confianza

## Voz y segundo plano
- "Hablar" dicta un mensaje y "Voz" activa la lectura de respuestas
- `/vigila tema`: cada 12 horas aproximadamente te avisa para investigarlo en el navegador
- `/dejar tema`: deja de investigarlo

`app/debug.p12` es una firma solo para pruebas. No publiques APK firmados con ella.

## Control del teléfono
Activa "Control de Mi IA" en Ajustes > Accesibilidad. Cada orden pide confirmación.

- `/abrir app`, `/inicio`, `/atras`
- `/pantalla`, `/tocar texto`, `/escribir texto`, `/bajar`, `/subir`
- `/registro`: últimas acciones

Las órdenes de pantalla actúan sobre la app que queda detrás de Mi IA.

## Código
- `/programa tarea`: el modelo escribe JavaScript, lo confirmas y se ejecuta; si falla, propone una corrección (máximo 3 intentos)
- `/js código`: ejecuta tu propio JavaScript

El código corre en un proceso aislado sin red ni acceso a tus archivos, con un límite de 10 segundos. Requiere Android System WebView actualizado.

## Copias y consumo
- `/respaldo` y `/restaurar`: copia la memoria a un archivo JSON sin cifrar. No incluye el token ni el modelo
- `/consumo` y `/limite 50`: peticiones diarias a Gemini

## Compilar
Sube todo a GitHub (incluida la carpeta `.github`). En la pestaña Actions descarga el artefacto `apk`.

## Uso
Pon tu token en Ajustes. `/recuerda dato` guarda conocimiento y `/olvida palabra` lo borra.

## Fases
1. Chat, identidad y memoria
2. Modelo local
3. Investigación web y base de conocimientos con fuentes y confianza 
4. Voz y tareas en segundo plano
5. Control del teléfono con confirmación
6. Ejecución de código aislada
