Electricity Bill Calculation System

Folder layout
  src/BillCalculator.java   billing logic (edit your tariff slabs here)
  src/Server.java           web server + API
  public/index.html         page
  public/style.css          lime green design
  public/script.js          talks to the Java API

Run (JDK 8 or newer), from inside this folder:
  javac -d out src/*.java
  java -cp out Server

Then open http://localhost:8080
