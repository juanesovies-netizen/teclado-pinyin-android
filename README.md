# Teclado Pinyin (Android IME)

Teclado personalizado para Android (Kotlin + Jetpack Compose + `InputMethodService`) diseñado para escribir **Pinyin chino con tonos (acentos)**, **caracteres chinos simplificados (汉字)**, **Español (QWERTY con Ñ)** e **Inglés (QWERTY)** sin conexión.

## Características principales

- **Diseño limpio Negro Puro (AMOLED) sin bordes** (con opción de cambiar a tema Oscuro o Claro en Ajustes).
- **Pulsación larga en vocales (por defecto):** mantén pulsada `a`, `e`, `i`, `o`, `u` o `v` y desliza el dedo para insertar los tonos de Pinyin (`ā á ǎ à`, `ü ǖ ǘ ǚ ǜ`). En modo Español ofrece tildes (`á é í ó ú ü`) y signos (`¿ ¡`).
- **Ajustes en tiempo real desde la app:** cambia en cualquier momento entre:
  - **Pulsación larga**
  - **Números a tonos** (`ni3` → `nǐ`, `hao3` → `hǎo`, `lv4` → `lǜ`, siguiendo las reglas estándar de colocación de tonos de Hanyu Pinyin)
  - **Barra superior de tonos** (muestra las 4 variantes tonales de la sílaba actual y botón `ü`)
  - **Combinado** (todos los métodos activos simultáneamente)
- **Cambio rápido entre 3 idiomas (Español ⇄ Inglés ⇄ Pinyin):**
  - Deslizando izquierda o derecha sobre la **barra espaciadora** (`‹ es ›`, `‹ en ›`, `‹ pīnyīn ›` / `‹ py · 汉字 ›`).
  - Con el botón dedicado **`🌐`** (pulsación larga abre el selector de teclados del sistema).
- **Autocorrector completo en Español e Inglés (al pulsar espacio) + palabra literal:**
  - Diccionario offline de **Español** (`assets/es_dict.gzbin`): **655,380 palabras válidas** (conjugaciones, plurales, tildes y `ñ`).
  - Diccionario offline de **Inglés** (`assets/en_dict.gzbin`): **120,457 palabras válidas** con contracciones (`dont` → `don't`, `im` → `I'm`, `i` → `I`) y corrección de errores tipográficos (`teh` → `the`, `becuase` → `because`).
  - **Barra de 3 sugerencias fijas (`Izquierda | Centro | Derecha`):** si la palabra está mal escrita, a la izquierda aparece tu palabra literal para conservarla sin corregir, en el centro la corrección que se aplicará al pulsar espacio y a la derecha otra sugerencia; si está bien escrita, queda al centro con dos sugerencias a los lados.
  - Deshacer inmediato al pulsar Borrar justo después de una autocorrección.
- **Traductor online integrado en el teclado (`aあ` · +100 idiomas):**
  - Toca el botón discreto **`aあ`** en la barra superior para traducir en tiempo real directamente desde WhatsApp o cualquier app sin salir del teclado.
  - Incluye **detección automática de idioma (`Auto`)**, accesos rápidos fijados (`Español`, `Chino simplificado`, `Inglés`, `Chino tradicional`) y un **buscador instantáneo de más de 100 idiomas**.
  - Al traducir a chino muestra automáticamente tanto los caracteres (**汉字**) como su **Pīnyīn con tonos**, con botones de 1 toque para insertar cualquiera de los dos.
  - Escritura normal 100 % sin conexión: solo usa internet al abrir el traductor (activable/desactivable desde Ajustes).
- **Conversión offline a caracteres chinos (汉字):** diccionario completo integrado (`assets/pinyin_dict.gzbin`) con **26,700+ caracteres individuales con tonos** y **228,900+ palabras, frases y modismos (成语)** ordenados por frecuencia real de uso, con soporte para filtrado exacto por tono (`ma1` → `妈`, `mǎ` → `马`). Activable desde Ajustes o con un toque en **`Pīnyīn / 汉字`** en la barra superior del teclado.
- **Sugerencias de siguiente palabra (Español, Inglés y Chino):** predice la siguiente palabra en la barra superior en Español (`como` → `estás` → `bien`), en Inglés (`how` → `are` → `you`, `good` → `morning`), en Chino Pinyin con tonos (`nǐ` → `hǎo` → `ma`) y en Chino 汉字 (`你` → `好` → `吗`, `人工` → `智能`, con 22,000+ disparadores y aprendizaje local).
- **Zona de prueba integrada:** prueba todos los modos directamente dentro de la app.

## Descarga del APK

En cada push a `main`, GitHub Actions ejecuta las pruebas unitarias, compila el APK instalable y lo publica automáticamente en la sección de **Releases**:

- Última versión: `https://github.com/juanesovies-netizen/teclado-pinyin-android/releases/latest`

## Requisitos y compilación

- Android Studio / Android SDK (API 36, `minSdk = 26`)
- JDK 17

```bash
./gradlew testDebugUnitTest assembleDebug
```

El APK generado queda en `app/build/outputs/apk/debug/app-debug.apk`.

## Estructura del proyecto

- `app/src/main/kotlin/com/pinyin/keyboard/engine/` — Motor de reglas de tonos (`PinyinToneEngine`), diccionario Hanzi (`HanziDictionary`), autocorrectores de español e inglés (`SpanishAutocorrectEngine`, `EnglishAutocorrectEngine`), predictor de siguiente palabra (`NextWordPredictor`) y traductor online (`OnlineTranslator`).
- `app/src/main/kotlin/com/pinyin/keyboard/ime/` — Servicio `PinyinInputMethodService`, controlador (`PinyinImeController`) y UI del teclado en Compose (`KeyboardView`).
- `app/src/main/kotlin/com/pinyin/keyboard/settings/` — Preferencias reactivas (`KeyboardSettingsRepository`).
- `app/src/main/kotlin/com/pinyin/keyboard/ui/main/` — Pantalla de configuración y zona de prueba (`SettingsScreen`).
- `app/src/main/assets/es_dict.gzbin` — Diccionario offline de español (~655k palabras con frecuencias).
- `app/src/main/assets/pinyin_dict.gzbin` — Diccionario offline Pinyin → Hanzi (~26.7k caracteres + ~228.9k palabras/frases).
