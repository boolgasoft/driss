# Security policy

## Reporting a vulnerability

Please **do not open a public issue**. Use GitHub's private reporting instead: the
**Security** tab of this repository, then **Report a vulnerability**. Only the maintainer sees
the report.

The DRISS server types and moves the mouse on the computer it runs on: anything that lets
someone else drive it, crash it or read what is typed is worth reporting.

## Supported versions

Only the latest release is supported: fixes go into the next one.

## Known limitations, not vulnerabilities

These are documented in the README and are not bugs:

- the connection between the app and the server is **not encrypted**: use DRISS on a network
  you trust;
- the default password is `azerty`: change it in the server's settings;
- Windows does not let simulated input reach its secure desktop (UAC prompt, lock screen), nor
  windows running as administrator unless the server does too.
