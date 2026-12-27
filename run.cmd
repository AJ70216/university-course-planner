@echo off
setlocal
pushd "%~dp0"
if not exist build mkdir build
javac --release 17 -encoding UTF-8 -Xlint:all -Werror -cp lib/algs4.jar -d build/classes @sources.txt
if errorlevel 1 goto fail
if /I "%~1"=="test" (
    java -cp "build/classes;lib/algs4.jar" courseplanner.PlannerTests
) else (
    java -cp "build/classes;lib/algs4.jar" courseplanner.Main
)
if errorlevel 1 goto fail
popd
exit /b 0
:fail
echo Check the error above. A full JDK 17 or later is required on PATH.
pause
popd
exit /b 1
