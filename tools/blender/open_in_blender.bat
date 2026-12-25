@echo off
setlocal EnableDelayedExpansion
set "SCRIPT_DIR=%~dp0"
set "RIG=%~1"
if "%RIG%"=="" set "RIG=claws"

if /I "%RIG%"=="claws"   set "BLEND_NAME=cyber_claws_studio.blend"
if /I "%RIG%"=="gorilla" set "BLEND_NAME=gorilla_arms_studio.blend"
if /I "%RIG%"=="mantis"  set "BLEND_NAME=mantis_blades_studio.blend"
if not defined BLEND_NAME set "BLEND_NAME=cyber_claws_studio.blend"

set "BLENDER_EXE="
for %%I in (blender.exe) do set "BLENDER_EXE=%%~$PATH:I"
if not defined BLENDER_EXE (
  if exist "%LOCALAPPDATA%\Microsoft\WindowsApps\blender-launcher.exe" (
    set "BLENDER_EXE=%LOCALAPPDATA%\Microsoft\WindowsApps\blender-launcher.exe"
  )
)
if not defined BLENDER_EXE (
  for /d %%D in ("%ProgramFiles%\Blender Foundation\Blender*") do (
    if exist "%%~D\blender.exe" set "BLENDER_EXE=%%~D\blender.exe"
  )
)
if not defined BLENDER_EXE (
  for /d %%D in ("%LOCALAPPDATA%\Programs\Blender Foundation\Blender*") do (
    if exist "%%~D\blender.exe" set "BLENDER_EXE=%%~D\blender.exe"
  )
)

if not defined BLENDER_EXE (
  echo [HATA] Blender bulunamadi! https://www.blender.org/download/
  pause
  exit /b 1
)

set "BLEND_FILE=%SCRIPT_DIR%%BLEND_NAME%"
if not exist "!BLEND_FILE!" (
  echo [Chromeware Studio] !BLEND_NAME! olusturuluyor...
  start "" "!BLENDER_EXE!" --python "%SCRIPT_DIR%build_blend.py" -- --rig %RIG% --save
) else (
  echo [Chromeware Studio] Aciliyor: !BLEND_NAME!
  start "" "!BLENDER_EXE!" "!BLEND_FILE!" --python "%SCRIPT_DIR%chromeware_animator_addon.py" --python-expr "import sys; sys.path.insert(0, r'%SCRIPT_DIR%.'); import chromeware_animator_addon as a; a.schedule_gui_workspace_setup()"
)
endlocal
