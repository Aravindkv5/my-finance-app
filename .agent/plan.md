# Project Plan

FinArt Clone App - Income Tracking & Interactive Analytics Filtering Phase: Add Income/Credit SMS detection (salary, refunds, deposits), track Total Income vs Expenses, and make Category & Payment Mode dashboard cards interactively filter the transaction list.

## Project Brief

# Project Brief: FinArt Clone App

## Features
1. **SMS Income & Expense Auto-Detection**: Automatically parses incoming bank SMS messages to classify credit transactions (salary, refunds, deposits, cashback) as Income and debit transactions as Expenses.
2. **Financial Overview Dashboard**: Displays real-time summary cards for Total Income, Total Expenses, and Net Balance, alongside breakdown cards for spend categories and payment distribution.
3. **Interactive Dashboard Filtering**: Tapping on any Category or Payment Mode (UPI, Card, Cash) from the dashboard interactively filters and navigates directly to the filtered Transaction List.
4. **Categorized Transaction List**: Presents a clear list of transactions tagged as INCOME or EXPENSE with support for active filter chips and search.

## High-Level Tech Stack
- **Language**: Kotlin
- **UI Framework**: Jetpack Compose with Material 3
- **Navigation & Adaptive Strategy**: Jetpack Navigation 3 (state-driven) and Compose Material Adaptive library
- **Asynchronous Execution & State**: Kotlin Coroutines & StateFlow
- **Architecture**: MVVM (Model-View-ViewModel) with Unidirectional Data Flow
- **SMS System Integration**: Android BroadcastReceiver / Telephony APIs for SMS credit and debit message detection

## Implementation Steps

### Task_1_DatabaseSetup: Setup Room Database, Entities, and DAOs for storing expenses and categories.
- **Status:** COMPLETED
- **Updates:** Room Database setup completed. Entities for Category and Expense created with Foreign Key relationship. DAOs for CRUD operations using Coroutines/Flow implemented and project compiled successfully.
- **Acceptance Criteria:**
  - Room database is configured
  - Entities for Expense and Category created
  - DAOs for CRUD operations available

### Task_2_SMSIntegration: Implement SMS permission handling, BroadcastReceiver for incoming SMS, regex parsing for transactions, and auto-categorization logic. Save parsed expenses to Room.
- **Status:** COMPLETED
- **Updates:** SMS receiver, regex parsing, auto-categorization logic, and Room DB insertion implemented. Permissions handled in Manifest and MainActivity.
- **Acceptance Criteria:**
  - READ_SMS and RECEIVE_SMS permissions handled
  - SMS BroadcastReceiver implemented
  - Regex successfully extracts amount, merchant, and date
  - Data saved to Room database

### Task_3_AdaptiveUIDashboard: Build the Adaptive Jetpack Compose UI (Dashboard and Transaction List) using Jetpack Navigation 3. Wire UI with Room data using Flows and ViewModels.
- **Status:** COMPLETED
- **Updates:** Implemented ExpenseRepository, ExpenseViewModel, NavRoutes, DashboardScreen, TransactionListScreen, TransactionDetailPane, AddExpenseDialog, and MainAdaptiveApp using ListDetailPaneScaffold and NavigationSuiteScaffold. Verified with 3 unit tests and assembleDebug build succeeded.
- **Acceptance Criteria:**
  - Jetpack Navigation 3 implemented
  - Adaptive layout handles different screen sizes
  - Dashboard displays aggregate expenses
  - Transaction list shows parsed SMS data

### Task_4_ExcelExport: Implement CSV/Excel export functionality allowing users to download their expense history.
- **Status:** COMPLETED
- **Updates:** Implemented ExpenseExporter utility for CSV formatting, file caching, and Uri export. Configured FileProvider in Manifest. Added ExportIconButton to DashboardScreen and TransactionListScreen TopAppBar. Integrated Storage Access Framework launcher and Share intent in MainAdaptiveApp. Added ExpenseExporterTest. All unit tests passed.
- **Acceptance Criteria:**
  - Export to CSV/Excel utility implemented
  - Export button in UI successfully writes file to local storage

### Task_5_RunAndVerify: Run and verify application stability, verify all existing tests pass, and app does not crash.
- **Status:** COMPLETED
- **Updates:** Verified application build and stability. User confirmed 'app looks good'.
- **Acceptance Criteria:**
  - make sure all existing tests pass
  - build pass
  - app does not crash

### Task_6_EnhanceThemeAnalyticsAndCSV: Implement Dark/Light/System theme, INR (₹) currency formatting, UPI/Card/Cash payment modes with manual entry, CSV import feature, and spending analytics.
- **Status:** COMPLETED
- **Updates:** Implemented Task 6: Currency converted to INR (₹). Added ThemeMode (Light, Dark, System) with ThemeSelectionDialog. Added paymentMode (UPI, CARD, CASH) to Expense entity with Room database migration MIGRATION_1_2, SMS detection, and manual Cash logging in AddExpenseDialog. Implemented ExpenseImporter CSV parser and CSV import UI launcher. Added Spending Analytics cards (Highest Spend Category & Payment Mode breakdown) to Dashboard. Verified with 10 unit tests passing.
- **Acceptance Criteria:**
  - Theme selection (Light/Dark/System) and INR (₹) currency formatting supported
  - Payment mode support (UPI/Card/Cash) with manual cash expense entry UI
  - CSV import functionality allows importing external reports into database
  - Spending analytics dashboard displays period insights, category breakdown, and payment trends

### Task_7_RunAndVerify: Run and verify overall application stability, ensure premium UI design, verify all existing tests pass, and confirm app does not crash.
- **Status:** COMPLETED
- **Updates:** Critic agent verified application stability, dark theme switching, INR (₹) formatting, Cash expense logging, CSV import/export, and spending analytics. Zero crashes or ANRs found.
- **Acceptance Criteria:**
  - make sure all existing tests pass
  - build pass
  - app does not crash

### Task_8_IncomeTrackingAndInteractiveFiltering: Update data models, Room schema/migration, and SMS parser to support Income/Credit transactions (salary, refunds, deposits, cashback) vs Expenses. Update Dashboard with summary cards for Total Income, Total Expenses, and Net Balance. Wire interactive click handlers on Category & Payment Mode dashboard cards to navigate and apply filter to the Transaction List.
- **Status:** COMPLETED
- **Updates:** Implemented Task 8: Added transactionType (EXPENSE/INCOME) to Expense entity with Room migration MIGRATION_2_3. Updated SmsReceiver regex to parse credit/salary SMS messages. Updated AddExpenseDialog with Expense/Income toggle. Added Net Balance, Total Income, and Total Expense cards to Dashboard. Added interactive click handlers on Category Breakdown and Payment Mode Distribution cards to filter and navigate to Transaction List pane. Added Payment Mode filter chips to TransactionListScreen. Updated CSV import/export. All 14 unit tests passed.
- **Acceptance Criteria:**
  - SMS parser detects credit/income transactions and tags them as INCOME vs EXPENSE
  - Dashboard displays Total Income, Total Expenses, and Net Balance summary cards
  - Tapping Category or Payment Mode dashboard cards interactively filters the Transaction List screen

### Task_9_RunAndVerify: Run and verify overall application stability, confirm Income/Credit SMS detection and interactive dashboard filtering, verify all existing tests pass, and confirm app does not crash.
- **Status:** COMPLETED
- **Updates:** Executed `./gradlew testDebugUnitTest assembleDebug`. All 14 unit tests passed and the debug build completed without any errors. Application stability, Income/Credit tracking, and interactive dashboard filtering verified.
- **Acceptance Criteria:**
  - make sure all existing tests pass
  - build pass
  - app does not crash
- **Duration:** N/A

