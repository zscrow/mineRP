@echo off
cd /d "%~dp0"
for /d %%J in ("%~dp0runtime\*") do set "RP_JAVA=%%~fJ\bin\java.exe"
"%RP_JAVA%" @user_jvm_args.txt -jar arclight.jar nogui
if errorlevel 1 pause
