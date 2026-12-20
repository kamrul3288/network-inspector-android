# Security

Network Inspector stores HTTP traffic — including auth headers, tokens and bodies — in plain text on the device,
by design, for debugging. It is meant for debug/dev builds only; ship `network-inspector-no-op` instead.

If you find a vulnerability in the library itself (for example the inspector's screens being reachable from
other apps, data written outside the app's private storage, or the viewer page executing recorded content),
please report it privately through **GitHub → Security → Report a vulnerability** on this repository rather
than in a public issue. You will get an answer within a few days.
