Simonas Tamkevicius and Jordan Fulawka

This program was created with the starter code provided by Professor Fei Song

### How to run

Run ```make``` to compile the program

Run ```make clean``` to remove all the compiled files so you can rebuild

(On Linux Server)
For the scanner run:
```java -cp /usr/share/java/java-cup-0.11b.jar:/usr/share/java/java-cup-0.11b-runtime.jar:. Scanner < <filename>.cm```
or
```make scan FILE=fac.cm```


For parser without abstract syntax tree:
```java -cp /usr/share/java/java-cup-0.11b.jar:/usr/share/java/java-cup-0.11b-runtime.jar:. CM <filename>.cm```
or
```make parse FILE=fac.cm```


For parser with abstract syntax tree:
```java -cp /usr/share/java/java-cup-0.11b.jar:/usr/share/java/java-cup-0.11b-runtime.jar:. CM -a <filename>.cm```
or
```make parse FILE=fac.cm FLAGS=-a```

For semantic analyzer:
```java -cp /usr/share/java/java-cup-0.11b.jar:/usr/share/java/java-cup-0.11b-runtime.jar:. CM -s <filename>.cm```
or
```make parse FILE=fac.cm FLAGS=-s```

For code generation:
```java -cp /usr/share/java/java-cup-0.11b.jar:/usr/share/java/java-cup-0.11b-runtime.jar:. CM -c <filename>.cm```
or
```make parse FILE=fac.cm FLAGS=-c```