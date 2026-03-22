#  Smart Parking Lot System

A Java Swing desktop application that simulates a smart parking lot using the **Banker's Algorithm** for deadlock-free slot allocation.

---

##  About the Project

This project was developed as part of an Operating Systems course to demonstrate the practical application of the **Banker's Algorithm** in a real-world scenario — a parking lot management system.

When a car enters, the system runs a **safety check** before granting a slot. If the resulting state is safe (no deadlock possible), the slot is allocated and a unique **exit code** is generated. The car must enter this code to release the slot on exit.

---

##  Banker's Algorithm — How It Works Here

The Banker's Algorithm is a **deadlock avoidance** algorithm used in operating systems to manage resource allocation safely.

In this parking system:
- Each **parking slot** = one resource unit
- Each **car** = one process requesting a resource
- On every entry request, the system simulates the allocation and checks if a **safe sequence** still exists
- Only if the state remains safe is the slot granted

| OS Concept | Parking Equivalent |
|---|---|
| Resource | Parking slot |
| Process | Car |
| Allocation | Assigned slot |
| Available vector | Free slots |
| Safe state | All cars can eventually exit |

---

##  Features

- 20 parking slots managed via Banker's Algorithm
- Unique 6-character exit code generated on entry
- Live slot grid — green (free) / red (occupied)
- Parked vehicles table with slot numbers
- Activity log with timestamps
- Deadlock-free allocation guaranteed
- Clean dark-themed Java Swing UI

---

##  Tech Stack

- **Language:** Java
- **UI Framework:** Java Swing (AWT)
- **Algorithm:** Banker's Algorithm (Deadlock Avoidance)
- **IDE:** NetBeans / VS Code

---


### Prerequisites
- JDK 11 or above
- VS Code with [Extension Pack for Java](https://marketplace.visualstudio.com/items?itemName=vscjava.vscode-java-pack)


