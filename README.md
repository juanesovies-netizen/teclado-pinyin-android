# Teclado Pinyin (Android IME)

Teclado personalizado para Android (Kotlin + Jetpack Compose + `InputMethodService`) diseñado para escribir **Pinyin chino con tonos (acentos)**, **Español (QWERTY con Ñ)** y **caracteres chinos simplificados (汉字)** sin conexión.

## Características principales

- **Pulsación larga en vocales (por defecto):** mantén pulsada `a`, `e`, `i`, `o`, `u` o `v` y desliza el dedo para insertar los tonos de Pinyin (`ā á ǎ à`, `ü ǖ ǘ ǚ ǜ`). En modo Español ofrece tildes (`á é í ó ú ü`) y signos (`¿ ¡`).
- **Ajustes en tiempo real desde la app:** cambia en cualquier momento entre:
  - **Pulsación larga**
  - **Números a tonos** (`ni3` → `nǐ`, `hao3` → `hǎo`, `lv4` → `lǜ`, siguiendo las reglas estándar de colocación de tonos de Hanyu Pinyin)
  - **Barra superior de tonos** (muestra las 4 variantes tonales de la sílaba actual y botón `ü`)
  - **Combinado** (todos los métodos activos simultáneamente)
- **Cambio rápido Español ⇄ Pinyin:**
  - Deslizando izquierda o derecha sobre la **barra espaciadora**.
  - Con el botón dedicado **`🌐 ES / PY`** (pulsación larga abre el selector de teclados del sistema).
- **Autocorrector completo de Español (al pulsar espacio):** diccionario offline con más de **655,000 palabras válidas** (conjugaciones, plurales, tildes y `ñ`). Corrige automáticamente tildes faltantes (`tambien` → `también`, `espanol` → `español`, `manana` → `mañana`) y errores tipográficos (`porqeu` → `porque`, `tehclado` → `teclado`) al pulsar la barra espaciadora, con sugerencias en la barra superior y deshacer inmediato al pulsar Borrar.
- **Conversión offline a caracteres chinos (汉字):** diccionario completo integrado (`assets/pinyin_dict.gzbin`) con **26,700+ caracteres individuales con tonos** y **228,900+ palabras, frases y modismos (成语)** ordenados por frecuencia real de uso, con soporte para filtrado exacto por tono (`ma1` → `妈`, `mǎ` → `马`). Activable desde Ajustes o con un toque en **`Pīnyīn / 汉字`** en la barra superior del teclado.
- **Sugerencias de siguiente palabra (Español y Chino):** predice la siguiente palabra en la barra superior en Español (`como` → `estás`, `te`, `va`, `siempre` → `bien`), en Chino Pinyin con tonos (`nǐ` → `hǎo` → `ma`) y en Chino 汉字 (`你` → `好` → `吗`, `人工` → `智能`, con 22,000+ disparadores y aprendizaje local de pares frecuentes).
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

- `app/src/main/kotlin/com/pinyin/keyboard/engine/` — Motor de reglas de tonos (`PinyinToneEngine`), diccionario Hanzi (`HanziDictionary`) y autocorrector de español (`SpanishAutocorrectEngine`).
- `app/src/main/kotlin/com/pinyin/keyboard/ime/` — Servicio `PinyinInputMethodService`, controlador (`PinyinImeController`) y UI del teclado en Compose (`KeyboardView`).
- `app/src/main/kotlin/com/pinyin/keyboard/settings/` — Preferencias reactivas (`KeyboardSettingsRepository`).
- `app/src/main/kotlin/com/pinyin/keyboard/ui/main/` — Pantalla de configuración y zona de prueba (`SettingsScreen`).
- `app/src/main/assets/es_dict.gzbin` — Diccionario offline de español (~655k palabras con frecuencias).
- `app/src/main/assets/pinyin_dict.gzbin` — Diccionario offline Pinyin → Hanzi (~26.7k caracteres + ~228.9k palabras/frases).
