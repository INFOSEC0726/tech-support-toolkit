# Security and privacy

Report vulnerabilities privately to [info@techsupportedu.in](mailto:info@techsupportedu.in). Include the affected version and a synthetic reproduction. Use a private channel for exploit details, credentials or personal documents.

Toolkit processes supported files locally and uses the Storage Access Framework for user-selected input and output. Its FileProvider is non-exported and shares a scoped cache path. Android backup is disabled. Camera and microphone permissions are requested in the corresponding workflows. The app source manifest declares no Internet permission. The external Play Store handles update delivery.

File and text encryption use authenticated AES-GCM and password-derived keys. Keep original data until a decrypted output has been validated. Notes are app-private preferences and the encrypted Secure Notes tool remains on the roadmap. Treat SHA-1 and MD5 as legacy checksums, and keep signing keys, environment files and test account details outside Git.

The submission review covers the index and reachable Git history using credential patterns and sensitive filename checks. It also inspects permissions, file sharing, and offline processing boundaries. These checks provide scoped evidence. Dependency advisory review, live camera and speech tests, and Play-delivered update tests remain part of release QA. [Test and security evidence](docs/TEST_REPORT.md)
