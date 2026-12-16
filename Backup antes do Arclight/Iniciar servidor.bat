@echo off
cd /d "%~dp0"
for /d %%J in ("%~dp0runtime\*") do set "PATH=%%~fJ\bin;%PATH%"
call run.bat nogui
