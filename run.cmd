@echo off
setlocal
pushd "%~dp0" || exit /b 1
if not exist "target\fitness-app.jar" (
    call mvnw.cmd -B -ntp clean verify
    if errorlevel 1 goto failed
)
java -jar "target\fitness-app.jar" %*
if errorlevel 1 goto failed
popd
exit /b 0

:failed
echo Check the error above. Run .\mvnw.cmd clean verify to rebuild.
pause
popd
exit /b 1
