@echo off
chcp 65001 >nul
title Bird ID Training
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
echo   Bird ID Training  (needs GPU + torch/torchvision)
echo   train.cmd                       full run
echo   train.cmd --time-budget 110m    time limited
echo   train.cmd --resume              continue last
echo.
%PY% -m birdai.train --workers 12 %*
pause
