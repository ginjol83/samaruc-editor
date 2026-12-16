# Releases públicas de Samaruc

Este documento describe la separación entre el repositorio de desarrollo y la distribución pública.

## Arquitectura

- **Desarrollo:** `ginjol83/samaruc-editor`. Puede pasar a privado sin afectar a las descargas.
- **Distribución:** `ginjol83/samaruc-releases`. Público, contiene solo releases, binarios, notas y la web de descargas.
- **Origen de datos de la web:** la API pública de GitHub Releases de `ginjol83/samaruc-releases`.

El código Java, los FXML, los bundles y el histórico de commits no se copian al repositorio de releases. El workflow solo publica los artefactos de `release/publish/` y el contenido de `site/`.

## Configuración inicial en GitHub

Estos pasos son manuales y solo se hacen una vez.

1. Crear el repositorio público `ginjol83/samaruc-releases` con un `README.md` inicial en la rama `main`. No subir código del editor.
2. Habilitar GitHub Pages en ese repositorio:
   - `Settings` → `Pages` → `Build and deployment`.
   - `Source`: `Deploy from a branch`.
   - `Branch`: `gh-pages` → `/ (root)`.
   - Si `gh-pages` no existe todavía, dejar este paso para después del primer workflow: `peaceiris/actions-gh-pages` crea y actualiza esa rama automáticamente.
3. Crear un token de acceso con permisos **solo** sobre `ginjol83/samaruc-releases`:
   - Fine-grained token: `Repository permissions` → `Contents: Read and write`.
   - Classic token: seleccionar únicamente ese repositorio y el ámbito `repo`.
   - No incluir permisos sobre `samaruc-editor` ni sobre otros repositorios.
4. En `ginjol83/samaruc-editor`, añadir el token como secreto de Actions:
   - `Settings` → `Secrets and variables` → `Actions` → `New repository secret`.
   - Nombre exacto: `SAMARUC_RELEASE_TOKEN`.
   - Valor: el token del paso anterior.

Si el secreto falta, el workflow se detiene antes de compilar y muestra un mensaje explicando cómo crearlo. Nunca poner el token en archivos, logs ni artefactos.

## Publicar una versión

1. Sincronizar la versión en los cuatro lugares que la contienen:
   - `pom.xml` → `<version>X.Y.Z</version>`
   - `VERSION.txt` → `X.Y.Z`
   - `build-release.ps1` → `$MainJar = 'samaruc-X.Y.Z.jar'` y `--app-version 'X.Y.Z'`
   - `CHANGELOG.md` → sección `## X.Y.Z - fecha`
2. Commitear y hacer push de esos cambios.
3. Crear y subir la etiqueta:

   ```powershell
   git tag vX.Y.Z
   git push origin vX.Y.Z
   ```

La etiqueta dispara `.github/workflows/release.yml` en `windows-latest`. El workflow:

- Valida que la etiqueta tenga formato `vX.Y.Z` y que exista `SAMARUC_RELEASE_TOKEN`.
- Comprueba que las cuatro versiones coinciden.
- Ejecuta `mvn -q test`.
- Instala WiX 3.11.2 (necesario para MSI; WiX 4 no sirve a `jpackage` en Windows).
- Ejecuta `build-release.ps1 -InstallerType both -KeepTarget`.
- Prepara `release/publish/` con `scripts/prepare-release.ps1`.
- Crea la release `vX.Y.Z` en `ginjol83/samaruc-releases` con las notas de `CHANGELOG.md` y adjunta los binarios.
- Publica `site/` en la rama `gh-pages` del repositorio de releases.

## Artefactos publicados

| Archivo | Origen | Descripción |
| --- | --- | --- |
| `samaruc-X.Y.Z.jar` | `release/input/` | Fat JAR ejecutable con Java 17+. |
| `Samaruc-Setup-X.Y.Z.exe` | `release/` | Instalador/ejecutable de Windows generado por `jpackage`. |
| `Samaruc-Setup-X.Y.Z.msi` | `release/` | Instalador MSI generado con WiX 3. |

No se publica ZIP porque `build-release.ps1` no genera ZIP. Tampoco se publican `original-samaruc-*.jar`, `dependency-reduced-pom.xml`, fuentes ni logs.

### Runtime y poda del paquete

- **Módulos del runtime**: la variable `$RuntimeModules` de `build-release.ps1` fija los módulos que jpackage enlaza. Salen de `jdeps --ignore-missing-deps --multi-release 17 --print-module-deps` sobre el JAR de la app, `libs/emulators/jspeccy/JSpeccy.jar` y `libs/emulators/emulicious/Emulicious.jar`. Se añaden a mano los que se cargan como servicio y jdeps no ve (`jdk.crypto.*`, `jdk.charsets`, `jdk.localedata`, `jdk.zipfs`, `jdk.accessibility`). Si una dependencia nueva usa otro módulo del JDK, hay que añadirlo ahí o fallará solo en la versión instalada.
- **`java.exe` dentro del runtime**: `--jlink-options` se pasa sin `--strip-native-commands`, así que el runtime incluye `bin\java.exe`. `EmulatorLauncher` lo usa (`JavaExecutableLocator`) para lanzar JSpeccy y Emulicious en equipos sin Java instalado. No quitar esa opción.
- **Poda de `libs/`**: después de copiar `libs/` a la app-image, `scripts/prune-release.ps1` aplica las reglas de `scripts/release-prune.txt` y borra del paquete lo que Samaruc no usa. Para ver qué borraría: `scripts\prune-release.ps1 -AppDir release\Samaruc -WhatIf`. Las reglas se comprueban con `ToolchainBuildIntegrationTest`, que compila las plantillas y los samples de cada plataforma con los devkits de una carpeta: el workflow de release lo ejecuta contra `release\Samaruc` antes de publicar y para si falla. En local, después de `build-release.ps1`: `mvn -q -Dtest=ToolchainBuildIntegrationTest "-Dsamaruc.toolchains.root=release\Samaruc" test`. Si se añade una plataforma o una opción de compilación, añadir su caso al test.

### Firma de los instaladores

Sin firma Authenticode, Windows SmartScreen avisa de "editor desconocido" al abrir el EXE o el MSI descargado. El workflow de release firma ambos con `scripts/sign-release.ps1` si existen estos secretos del repositorio (Settings > Secrets and variables > Actions):

- `SAMARUC_SIGN_PFX_BASE64`: el certificado de firma de código `.pfx` en Base64 (`[Convert]::ToBase64String([IO.File]::ReadAllBytes('cert.pfx'))`).
- `SAMARUC_SIGN_PFX_PASSWORD`: su contraseña.

Sin ellos el paso solo avisa y la release sale sin firmar, como hasta ahora. La firma usa SHA-256 con sello de tiempo de DigiCert (`/tr`), así que sigue siendo válida cuando caduque el certificado. El SHA-256 que comprueba la actualización desde la app lo calcula GitHub sobre el fichero ya firmado.

Dónde conseguir el certificado: una CA comercial (certificado OV; desde 2023 van en token hardware o en un servicio en la nube, y entonces hay que adaptar el script al proveedor), Azure Trusted Signing (cuota mensual baja; firma con su propia acción en lugar de `.pfx`) o SignPath Foundation (gratuito para proyectos open source que cumplan sus requisitos). La reputación de SmartScreen se acumula por certificado: los primeros días puede seguir apareciendo el aviso.

### UpgradeCode de los instaladores (no cambiar)

`build-release.ps1` fija `--win-upgrade-uuid 2A905355-941A-390E-B69F-2D73E820E907` (variable `$WinUpgradeUuid`). Es el `UpgradeCode` que jpackage derivó para todas las versiones publicadas desde 1.2.0 hasta 1.3.7 (leído de sus MSI). Gracias a él, un MSI/EXE de una versión mayor **sustituye** a la instalada: jpackage incluye una tabla `Upgrade` que desinstala las versiones anteriores y rechaza instalar encima de una más nueva.

- Si este valor cambia, la nueva versión se instala **al lado** de la anterior (dos Samaruc en "Aplicaciones") y la actualización desde la propia aplicación deja de funcionar.
- La versión de cada release debe ser **mayor** que la anterior: el instalador no sustituye una versión igual.
- Para comprobarlo en un MSI generado: tabla `Property`, clave `UpgradeCode` (por ejemplo, con el objeto COM `WindowsInstaller.Installer` de PowerShell).

### Actualización desde la aplicación

Desde la versión que incluye **Ayuda > Buscar actualizaciones...**, Samaruc consulta `https://api.github.com/repos/ginjol83/samaruc-releases/releases/latest` (sin token) y depende de que cada release cumpla esto:

- Tag `vX.Y.Z` con una versión **mayor** que la anterior. Los borradores y las prereleases se ignoran.
- Un único asset `.msi` (`Samaruc-Setup-X.Y.Z.msi`), con un nombre simple, sin rutas.
- El campo `digest` (`sha256:...`) que GitHub calcula para cada asset. Sin él, la aplicación no descarga nada y solo ofrece "Ver en la web".
- El cuerpo de la release se muestra como "Novedades" en el aviso.

El MSI se descarga en `%TEMP%\samaruc-updates\`, y el log de `msiexec` queda al lado (`Samaruc-Setup-X.Y.Z-install.log`). Ahí hay que mirar primero si una instalación falla.

**Prueba de punta a punta** (máquina virtual o Windows Sandbox):

1. Instalar la versión N (la primera que trae el actualizador) con su MSI.
2. Publicar una versión N+1 en un repositorio de pruebas con la misma forma (tag, MSI y release no marcada como prerelease).
3. Añadir `java-options=-Dsamaruc.update.repo=propietario/repositorio` en la sección `[JavaOptions]` de `C:\Program Files\Samaruc\app\Samaruc.cfg` de la instalación de pruebas.
4. En Samaruc: **Ayuda > Buscar actualizaciones... > Actualizar ahora**. Al terminar debe quedar **un solo** Samaruc en "Aplicaciones", con la versión N+1, y conservarse `~/.retroeditor.properties` y `~/.samaruc-editor/`.

## Web de descargas

El contenido está en `site/` y se publica tal cual en `gh-pages`:

- `index.html`: estructura accesible con cabecera, última versión, requisitos, historial y enlaces.
- `styles.css`: identidad visual réplica de RETROCUEVA (`#05060f`, `#0b0e1d`, neon `#39ff14`, cian `#00f0ff`, magenta `#ff2e97`, rejilla y scanlines).
- `app.js`: consulta `https://api.github.com/repos/ginjol83/samaruc-releases/releases`, filtra releases estables y dibuja versiones, fechas, notas y botones de descarga.
- `assets/logo.png`: logo reutilizado de `src/main/resources/icons/favicon.png`.
- `.nojekyll`: evita que GitHub Pages procese los archivos con Jekyll.

La página no mantiene una lista manual de versiones: muestra lo que haya en la API pública. Si el repo de releases no existe o no tiene releases, muestra un mensaje de error claro.

## Pasar el repositorio de desarrollo a privado

Una vez comprobada la primera publicación:

1. En `ginjol83/samaruc-editor`: `Settings` → `General` → `Change repository visibility` → `Private`.
2. Verificar que `ginjol83/samaruc-releases` sigue público.
3. Verificar que `https://ginjol83.github.io/samaruc-releases/` carga las descargas.
4. Comprobar que los enlaces `releases/latest` y los botones de descarga apuntan a `samaruc-releases`, no a `samaruc-editor`.

El secreto del workflow sigue guardado en el repositorio privado. Publicar una versión nueva sigue siendo solo crear la etiqueta `vX.Y.Z`.

## Resolución de problemas

- **`Falta el secreto SAMARUC_RELEASE_TOKEN`**: crear el token con acceso exclusivo a `samaruc-releases` y añadirlo como secreto de Actions en `samaruc-editor`.
- **`La etiqueta ... no tiene formato vX.Y.Z`**: usar `v1.3.6`, no `1.3.6`, `v1.3` ni `release-1.3.6`.
- **`Version incoherente`**: actualizar las cuatro ubicaciones indicadas arriba y volver a crear la etiqueta.
- **`No se encontró WiX 3`**: el workflow instala la versión 3.11.2; no sustituirla por WiX 4.
- **`No se pudo crear la release`**: comprobar que `samaruc-releases` existe y que el token tiene `Contents: write`. Si la etiqueta ya tiene release, borrarla o usar una versión nueva.
- **La web no muestra versiones**: comprobar que Pages usa la rama `gh-pages` y que la release en `samaruc-releases` no está marcada como draft o prerelease.

## Seguridad

- El principio de menor privilegio se aplica al token: solo `samaruc-releases`.
- Rotar el token periódicamente y actualizar el secreto cuando caduque.
- El workflow no hace checkout del repositorio de releases ni copia `src/`, `libs/`, `docs/` ni `target/` completos al repositorio público.
- Las notas se leen de `CHANGELOG.md` y se adjuntan como texto; no se interpreta HTML procedente de la API.
