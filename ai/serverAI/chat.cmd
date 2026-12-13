@echo off
chcp 65001 >nul
title Chat Service - port 8001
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
set "PYTHONIOENCODING=utf-8"
set "HF_HUB_OFFLINE=1"
set "TRANSFORMERS_OFFLINE=1"

netstat -ano | findstr ":8001" | findstr LISTENING >nul 2>&1
if not errorlevel 1 (
  echo [INFO] Port 8001 is already in use - the chat service may already be running.
  echo        Check http://127.0.0.1:8001/health
  pause
  exit /b
)

echo.
echo   Chat Service   http://127.0.0.1:8001/
echo   Python : %PY%
echo   Note   : the web UI on 8000 needs this service too
echo   Stop   : Ctrl+C
echo   Loading model, about 10s ...
echo.

%PY% chat_service.py

echo.
echo   Service stopped.
pause
