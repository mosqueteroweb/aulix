# aulix

**Autor: Mosqueteroweb.** Licencia [GPLv3](LICENSE).

App Android, sin conexión, para el seguimiento de clases: lo visto en cada sesión, ideas para las siguientes y horario semanal. La especificación está en `# App Android para el seguimiento de clases.md`.

<p align="center"><a href="https://github.com/mosqueteroweb/fdroid"><img src="https://img.shields.io/badge/F--Droid-repo_Mosqueteroweb-1976D2?style=for-the-badge&logo=fdroid&logoColor=white" alt="F-Droid"></a></p>

<p align="center">
  <img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/1.png" width="200" alt="Clases del día">
  <img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/2.png" width="200" alt="Módulos">
  <img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/3.png" width="200" alt="Ajustes y horario semanal">
</p>

<p align="center">
  <img src="fastlane/metadata/android/es-ES/images/phoneScreenshots/5.png" width="500" alt="Clases del día y registro del módulo, con un plegable abierto">
</p>

## Plegables y tablets

Con la pantalla ancha (un plegable abierto o una tablet), **Hoy** y **Módulos** se ven en dos paneles: la lista a la izquierda y, a la derecha, el registro y las ideas del módulo elegido. Al plegar o girar no se pierde lo que se está escribiendo.

## Cada curso, de cero

En **Ajustes → Empezar nuevo curso** un asistente guarda una copia del curso que termina, pide los módulos del curso nuevo y su horario de lunes a viernes (6 horas al día; las horas seguidas del mismo módulo forman una sola clase) y, al confirmar, borra todo lo anterior y crea el curso nuevo. Una instalación nueva empieza vacía y lleva directamente a ese asistente. El curso antiguo se puede consultar restaurando su copia.

## Registro del curso en PDF

Ajustes → **Exportar registro en PDF** genera un documento con todo lo visto en clase en cada módulo, por fechas, y sus ideas, útil para la memoria o para preparar el curso siguiente. El asistente de nuevo curso también ofrece guardarlo antes de borrar el curso.

## Copias de seguridad

- **Automática:** cada 2 semanas en `Descargas/Aulix`, conservando solo las 3 más recientes (Android 10 o posterior). En Ajustes se ve la fecha de la última y hay un botón para hacerla al momento.
- **Manual:** Ajustes → Exportar, al archivo que elijas. Estas no se borran nunca.
- **Antes de restaurar:** la app guarda en `Descargas/Aulix` lo que hay en ese momento (las 3 últimas, Android 10 o posterior). Si el archivo elegido no es una copia de Aulix o está vacío, lo rechaza sin cambiar nada.

## Instalar

Desde F-Droid: añade el repositorio de Mosqueteroweb, `https://mosqueteroweb.github.io/fdroid/repo` ([cómo](https://github.com/mosqueteroweb/fdroid)), e instala Aulix. Las actualizaciones llegan solas. Android 8.0 o superior.

Si tenías una versión anterior a la 1.2.0 instalada a mano, está firmada con otra clave: exporta la copia de seguridad (Ajustes → Exportar), desinstala, instala desde F-Droid y restaura la copia.

## Compilar

Requiere JDK 17 y el SDK de Android (plataforma 36). La ruta del SDK va en `local.properties`, que no se sube al repositorio.

```bash
./gradlew testDebugUnitTest assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/aulix-<versión>-debug.apk`.

Las versiones publicadas se compilan con `./gradlew testDebugUnitTest assembleRelease` y se firman con una clave que no está en el repositorio (`~/.config/aulix/`, creada una sola vez con `scripts/setup-signing.sh`). Salen en `app/build/outputs/apk/release/aulix-<versión>-release.apk`.

## Versiones

La versión es `MAJOR.MINOR.PATCH` y está en `version.properties`. Se cambia con:

```bash
./scripts/bump-version.sh patch   # actualización menor: 1.0.1 -> 1.0.2
./scripts/bump-version.sh minor   # actualización mayor: 1.0.2 -> 1.1.0
./scripts/bump-version.sh major   # paso a 2.x, solo cuando se decida
```

`VERSION_CODE` sube en 1 cada vez, como exige Android para actualizar.

Cada versión publicada:

1. Se desarrolla en una rama y entra en `main` mediante un PR con commit de merge, sin squash, para poder revertir cada cambio por separado.
2. Se etiqueta en `main` con `vX.Y.Z` y la etiqueta se sube a GitHub.

## Volver a una versión anterior

Las etiquetas `v*` marcan cada versión, tanto en local como en GitHub.

- Ver o compilar una versión antigua sin tocar `main`:

  ```bash
  git switch --detach v1.0.0
  ./gradlew assembleDebug
  git switch main
  ```

- Deshacer en `main` todos los cambios de una versión, dejando constancia en el historial: revertir su commit de merge.

  ```bash
  git revert -m 1 <commit-de-merge>
  ```

- Deshacer un solo arreglo: `git revert <commit>`.

Si el APK de una versión antigua tiene un `VERSION_CODE` menor que el instalado, Android no lo instala encima. Para volver a esa versión en el móvil: exportar la copia de seguridad desde Ajustes, desinstalar, instalar el APK antiguo y restaurar la copia.

## Credenciales

Ninguna credencial se sube al repositorio. La clave de firma y su contraseña están en `~/.config/aulix/`, y el envío del APK por Telegram (`scripts/send-apk-telegram.sh`) lee el token de `~/.config/aulix/telegram.env`.

## Licencia

Aulix es software libre bajo la licencia GNU GPLv3 (ver `LICENSE`). Las bibliotecas que incluye y sus licencias se pueden consultar en la propia app: Ajustes → Autoría y licencias.
