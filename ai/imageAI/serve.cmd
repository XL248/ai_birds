@echo off
chcp 65001 >nul
title Bird ID Service - port 8000
setlocal
set "PY="
if defined BIRDAI_PYTHON if exist "%BIRDAI_PYTHON%" set "PY=%BIRDAI_PYTHON%"
if not defined PY for %%P in (python.exe) do if exist "%%~$PATH:P" set "PY=%%~$PATH:P"
if not defined PY (
    py -3 -c "import sys" >nul 2>&1 && set "PY=py -3"
)
if not defined PY (
    echo [ERROR] Python 3.9+ not found.
    echo         Install Python and tick "Add Python to PATH",
    echo         or run first: set BIRDAI_PYTHON=C:\path\to\python.exe
    pause
    exit /b 1
)

cd /d "%~dp0"
set "PYTHONPATH=%~dp0src"
set "PYTHONIOENCODING=utf-8"

echo.
echo   Bird ID Service   http://127.0.0.1:8000/
echo   Python : %PY%
echo   Stop   : Ctrl+C
echo.

%PY% -m birdai.serve --port 8000 %*

echo.
echo   Service stopped.
pause
