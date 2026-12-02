# Notice Management System (College / School) — Prototype

A full-stack executable prototype implementing the Software Requirements Specification (SRS) and Data Flow Diagrams (Context, Level 1, and Level 2 DFDs) with a Java HTTP backend (in-memory store, no database required) and responsive web frontend (`frontend/`).

## Quick Start

1. Run `run.bat` (or run manually):
   ```powershell
   javac -d backend/out backend/src/nms/*.java
   java -Dnms.port=8080 -Dnms.baseDir=. -cp backend/out nms.Main
   ```
2. Open **http://127.0.0.1:8080** in your browser.

## Demo Accounts

| Role | Username | Password |
| :--- | :--- | :--- |
| **Administrator** | `admin` | `admin123` |
| **Teacher (CSE)** | `teacher` | `teacher123` |
| **Staff** | `staff` | `staff123` |
| **Student (CSE)** | `student` | `student123` |

## Implemented SRS & DFD Coverage

- **DFD 1.0 User Management & SRS 3.2.1**: Login with username/email + password, SHA-256 salted password hashing, role-based dashboards, and Admin user creation & enable/disable (`D1 User Database`).
- **DFD 2.0 Notice Creation & SRS 3.2.2**: Create notices with title, description, category, department, class/year, target audience, priority, and publication date; save as Draft or publish immediately (`D2 Notice Database`).
- **DFD 3.0 Notice Publication (Level 2: 3.1–3.4) & SRS 3.2.5**: Receive publish request, validate notice details & permissions, update notice status to Published, trigger Notification Service, and display publication status.
- **DFD 4.0 Notice Viewing & Searching & SRS 3.2.3**: Audience-aware notice board with live search by keyword, category, department, and publication date, plus notice detail modal and print support.
- **DFD 5.0 Notice Management & SRS 3.2.4**: Edit and delete notices with role & ownership authorization checks.
- **DFD 6.0 Notification Service**: Automatic dispatch of `In-App`, `Email`, and `SMS` (for Urgent notices) delivery records stored in `D4 Notification Database`, plus interactive notification bell & delivery audit logs.
- **DFD 7.0 Category & Department Management**: Admin CRUD for categories and departments (`D3 Category and Department Database`).
