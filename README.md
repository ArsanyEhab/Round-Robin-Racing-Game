# Round-Robin Racing Game (CSE233 Operating Systems Project)

This program simulates a car race. Every car is a Java thread. The **main thread** is a
**Round-Robin scheduler**: it gives each car a turn of one *time quantum*, waits until the
car yields, and then moves on to the next car in a fixed cyclic order (A → B → C → … → A).
Shared race data is protected by one mutex (`ReentrantLock`). The scheduler and the car
threads signal each other with condition variables, so no thread busy-waits.

All the optional bonus features are included: obstacles, boost zones, weather that a
separate Weather thread changes, random breakdowns and nitro boosts, and an animated GUI.

---

## 1. Requirements

| Item | Version |
|------|---------|
| Java Development Kit (JDK) | **17 or newer** (tested with JDK 21) |
| Operating system | Windows, Linux or macOS |
| Extra libraries | none (only the standard Java library and Swing) |

Check your installation with `java -version` and `javac -version`.

---

## 2. Build and run

### Windows
```bat
build.bat                 :: compiles everything into RoundRobinRace.jar
run.bat                   :: starts the graphical version
run.bat --console         :: console version (asks for the settings)
test.bat                  :: runs all automated test cases
```

### Linux / macOS
```sh
./build.sh
./run.sh
./run.sh --console
./test.sh
```

### Without the scripts
```sh
javac -d out $(find src -name "*.java")
java -cp out racegame.Main                      # GUI
java -cp out racegame.Main --console            # console
```

### In an IDE (IntelliJ IDEA / NetBeans / Eclipse)
1. Open the project folder.
2. Mark `src` as the *Sources Root* (and `test` as the *Test Sources Root*).
3. Run `racegame.Main` for the game, or `racegame.RaceTests` for the tests.

---

## 3. Input format / command-line options

```
java -jar RoundRobinRace.jar [options]

  --gui                 Graphical mode (default)
  --console             Console mode (on its own, it asks for the settings interactively)
  --cars N              Number of cars, 3-8 (default 4)
  --distance D          Finish-line distance in units (default 100)
  --quantum Q           Time quantum in simulation steps, 1-20 (default 3)
  --delay MS            Real milliseconds per simulation step (default 150)
  --speeds a,b,c        Custom base speeds per car (e.g. 4,3.5,3)
  --no-bonus            Disable obstacles, boosts, weather and random events
  --stop-at-winner      Stop as soon as the first car finishes
  --seed S              Random seed (same seed = same race)
  --autostart           GUI only: start the race immediately
  --help                Show this help
```

Examples:
```sh
java -jar RoundRobinRace.jar --console --cars 3 --quantum 2 --no-bonus
java -jar RoundRobinRace.jar --console --cars 5 --quantum 4 --stop-at-winner --seed 7
java -jar RoundRobinRace.jar --gui --cars 6 --quantum 3 --delay 100
```

### How the time quantum is measured
The quantum is measured in **simulation steps**. In one step a car moves once, by its
speed in distance units. Each step also takes `--delay` milliseconds of real time so you
can watch the race. With `--quantum 3 --delay 150`, every turn lets a car move 3 times
and lasts about 450 ms. If you change the quantum, each turn covers more or less
distance (see test T2).

---

## 4. GUI controls

| Control | What it does |
|---------|--------------|
| **Cars / Finish / Quantum / ms per step** | Race settings (locked while a race runs) |
| **Speed (units / step)** | One field per car, so each car's base speed can be set by hand (0.5 to 20). Fields appear or disappear when the number of cars changes |
| **Bonus features** | Turns obstacles, boost zones, weather and random events on or off |
| **Stop at first winner** | End the race as soon as the first car finishes |
| **Start Race / New Race** | Starts a race with the current settings (each new race gets a new track) |
| **Stop** | Stops the race safely after the current turn |

What the window shows:
* **Track**: one lane per car. The car that holds the turn glows yellow. Green bands are
  boost zones. Black ovals are oil spills and brown rocks are rocks. Rain is drawn as
  lines and fog as a white haze.
* **Round-Robin scheduler panel**: the cycle number, the current turn, the quantum, the
  weather, the cyclic turn order with each car's status, and the finishing order.
* **Scheduler log**: every turn, skip, event and the final results table.

The console version prints the same log and redraws a text track after every turn.

The results table also shows two real-clock times for each car:
* **Burst time**: how long the car was actually driving (the sum of its turns).
* **Time taken**: from the start of the race until the car crossed the finish line, including
  the time it waited for the other cars. A car that did not finish (DNF) shows `-`.

---

## 5. Project structure

All code is in one package, `racegame`: 13 short files (about 1,200 lines) plus one test file.

```
RoundRobinRacingGame/
├── src/racegame/
│   ├── Main.java           entry point (main thread = scheduler)
│   ├── Config.java         settings, validation, command-line parsing
│   ├── Scheduler.java      Round-Robin loop, starts + joins all threads
│   ├── CarThread.java      one thread per car
│   ├── WeatherThread.java  bonus: changes the weather periodically
│   ├── RaceState.java      SHARED DATA + lock + condition variables (monitor), movement + bonus rules
│   ├── Car.java            car data + Car.Status enum
│   ├── Track.java          finish line, boost zones, obstacles, Track.Weather enum
│   ├── Snapshot.java       immutable copy of the race for the views
│   ├── RaceListener.java   observer interface + Event enum
│   ├── ConsoleView.java    text log and track, results table, interactive setup
│   ├── RaceWindow.java     Swing window: settings, Start/Stop, scheduler panel, log
│   └── TrackPanel.java     draws the race
├── test/racegame/RaceTests.java   automated test cases T1-T7
├── docs/
│   ├── report/             project report (Word)
│   ├── diagrams/           flow diagram + class diagram (.drawio and .png)
│   ├── screenshots/        GUI and console screenshots
│   └── test-evidence/      saved test output and console runs
├── build.sh / build.bat
├── run.sh / run.bat
└── test.sh / test.bat
```

---

## 6. Tests

Run `test.bat` or `./test.sh`. The test runner covers every case from the project sheet:

| Test | What is checked |
|------|-----------------|
| T1 Normal race | 3 cars. Each cycle gives turns to the remaining cars in the order A, B, C |
| T2 Different quantum | Quantum 1, 3 and 6. Distance per turn = quantum × speed |
| T3 Car finishes early | A fast car is never scheduled after it finishes |
| T4 Simultaneous access | A car without the turn cannot move. In 30 races with 8 threads, at most 1 car is ever RUNNING |
| T5 Race termination | Stop-at-winner mode ends right after the winner. The Stop request ends the race |
| T6 Thread cleanup | All car threads and the weather thread are joined and no longer alive |
| T7 Bonus stress | 40 races with every bonus feature on always finish without deadlock |

Saved output is in `docs/test-evidence/`.

---

## 7. Bonus features

| Feature | Effect |
|---------|--------|
| Obstacles (per lane) | **Oil spill**: speed halved for 3 steps. **Rock**: the turn ends and the car loses its next turn (status BLOCKED) |
| Boost zones | Speed ×1.5 while inside the green zone |
| Weather | Clear ×1.0, Rain ×0.75, Fog ×0.6 for every car |
| Weather thread | A separate thread changes the weather at random intervals and every car reacts on its next step |
| Random events | Engine breakdown (3% per step: loses 1–2 turns) or nitro (4% per step: double speed for 3 steps) |
| GUI | Animated Swing window. The Round-Robin order stays visible in the scheduler panel |

---

## 8. Team responsibilities
 
Each member owns one part of the core requirements (sections A–E of the project sheet), plus the test cases that check that part.
 
| Member | Core requirement | Files | Test cases |
|--------|------------------|-------|------------|
| Arsany Ehab | **Round-Robin Scheduler**: main thread as scheduler, cyclic turn order, skipping finished cars, ending condition, joining threads. Also the report | `Scheduler`, `Main` | T1 Normal race, T5 Race termination |
| Omar Mustafa | **Car Threads**: one thread per car, position and status, moving only on its turn, quantum and movement rule, finishing | `CarThread`, `Car` | T2 Different quantum, T3 Car finishes early |
| Anas Radwan | **Shared Data and Synchronization**: mutex, condition variables for turn start/end, only the active car moves, no busy waiting | `RaceState` | T4 Simultaneous access, T6 Thread cleanup |
| Marwan Amer | **Race Setup** and **Race Progress and Results**: cars, finish line, quantum setting, initial configuration, track display, winner, finishing order. Also the README and screenshots | `Config`, `Track`, `ConsoleView` | Test evidence and screenshots |
