CIPHERMINT
Interactive Exam Builder and Encrypted Question Bank

RUN
Close any older running copy first, then double-click run.bat.
PowerShell (works from any directory):
& "C:\Users\acer\OneDrive\Desktop\Incryption and Decryption\run.bat"
IntelliJ: choose the CipherMint run configuration, or run CipherMint.main().
JDK 17 or newer is required. The launcher uses JAVA_HOME if set; otherwise JDK 24.
SQLite JDBC and its logging dependencies are bundled in lib. No database server
or separate SQLite installation is required. Keep the lib folder with the app.

FIRST USE
1. The first screen is Sign in to CipherMint.
2. Click New here? Create an account.
3. Enter your teacher name, a username (3-40 letters/numbers/dot/underscore/hyphen),
   and matching passwords of 12-256 characters.
4. Create Account & continue opens your Dashboard.
5. Add Subjects and questions, then build, preview, finalize, and export exams.
6. Sign Out / Lock when finished. Next time, sign in with the same credentials.

SAVING
Accepted edits save automatically to data/ciphermint.db in this project folder.
The dashboard footer shows the SQLite save revision. A save must commit before
success is reported. Failed edits are rolled back in memory and reported.
Closing and reopening the app retains the saved data. Unsaved editor fields are
not committed until you accept the editor. Five minutes of inactivity signs out.

ACCOUNTS AND ENCRYPTION
Each local account has a separate workspace. Passwords are salted PBKDF2 hashes;
workspace contents use AES-256-GCM encryption with a separately derived key.
Usernames and account metadata are readable in SQLite; question/answer contents,
exam snapshots, teacher display name, and attachments are encrypted in a BLOB.
There is no password recovery, administrator bypass, or cloud synchronization.

EXISTING FILES / BACKUPS
After signing in, open Backup & Settings -> Import / restore bank.
Select an existing .exambank file and enter that file's original password.
Review the confirmation: import REPLACES this account's workspace, so export a
backup first if it contains work you want to keep. Your source file is unchanged.
Your account's username/password remain unchanged, and imported content is
re-encrypted with your current account's key.

Save Encrypted Backup exports just the current account's workspace as .exambank.
The backup uses the exporting account's password. To restore on a new computer,
create/sign into an account and import it using the original backup password.
Do not delete data/ciphermint.db: it contains the local accounts and their data.

FEATURES
- Dashboard, subjects, grades/school years, and four question types.
- Search/filter questions; import validated question CSV files.
- Manual/random exam selection, question ordering, points, saved snapshots.
- Draft / Finalized / Archived exams; duplicate exams for revision.
- Separate student and teacher-answer-key PDF exports.
- Encrypted PDF/DOCX/TXT/PNG/JPG attachments and decrypted-copy export.
- Automatic SQLite saving, sign-out/idle lock, encrypted backup and import.

DOCUMENTATION
Workflow and limits: docs/WORKFLOW.md
Storage and security: docs/SECURITY.md
SQLite schema: docs/SQLITE_SCHEMA.sql
Question import example: docs/question-template.csv
Bundled driver provenance: lib/README.txt

CHECKS
Run test.bat for crypto, CSV, exam-snapshot, UI-form/render, SQLite authentication,
account isolation, transaction, tamper, backup, and fresh-process persistence
checks. They use disposable data in out, not your real database or bank files.
Screen previews are in out/previews. Native OS dialogs are not fully automated.

SOURCE
src/CipherMint.java        Application entry point
src/CipherMintLogin.java   Login and registration screens
src/CipherMintStore.java   SQLite accounts, encrypted workspace, transactions
src/ExamBankApp.java       Dashboard, editors, autosave, import, sign-out
src/Bank.java              Data model, validation, binary snapshot format
src/BankStore.java         Legacy .exambank reading and atomic file export
src/WorkspaceStore.java    Persistence interface
src/BankTheme.java         Green palette and UI components
src/QuestionCsv.java       Question CSV parser
src/ExamPdf.java           Student/teacher PDF export

The project directory retains its existing name. Previous .exambank files and
message.vault were not deleted. message.vault is from the original text-encryption
project and cannot be imported as an exam bank.

SHARE ONE SECURE FILE BETWEEN ACCOUNTS
1. Account A: Secure Files -> select a file -> Share Selected File.
2. Choose a separate 12-256 character sharing password and save the .cmshare file.
3. Copy/send the .cmshare file; give the recipient its password separately.
4. Account B: create a subject if needed, then Secure Files -> Import Encrypted Share.
5. Choose the file, destination subject, and sharing password.
The attachment is added and encrypted under B's account. Existing content is kept.
A keeps its original file. No account password needs to be shared.
Anyone with the package and sharing password can import it. Copies cannot be revoked.
Sharing is manual; this does not send files or synchronize accounts automatically.
