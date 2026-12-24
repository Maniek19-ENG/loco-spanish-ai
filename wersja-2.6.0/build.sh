CPB=lib/gson-2.14.0.jar:lib/okhttp-jvm-5.5.0.jar:lib/kotlinx-coroutines-core-jvm-1.11.0.jar:lib/okio.jar
CMP=$(ls cmp/*.jar | tr "\n" ":"); rm -rf out; kotlinc/bin/kotlinc -Xplugin=kotlinc/lib/compose-compiler-plugin.jar new/src new/stub -cp $CPB:$CMP:sdk/platforms/android-36/android.jar -jvm-target 17 -d out/app 2>&1 | grep -v Picked
kotlinc/bin/kotlinc new/test -cp fakeout:out/app:$CPB:$CMP:lib/junit-4.13.2.jar -jvm-target 17 -d out/test 2>&1 | grep -v Picked
java -cp fakeout:out/app:out/test:$CPB:lib/junit-4.13.2.jar:lib/hamcrest-core-1.3.jar:kotlinc/lib/kotlin-stdlib.jar org.junit.runner.JUnitCore com.locospanish.ai.CharakterTest com.locospanish.ai.RozmowaTest 2>&1 | grep -vE 'Picked|at (org.junit|java|jdk)'
