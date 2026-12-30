# Security

- The library starts no processes, does not use the network and handles no secrets.
- The program reads the files that its options name, and `update` replaces the file of `--baseline`.
- Reports, lockfiles, baselines and rules are read as data. A line that is not known is refused.
- An error message can quote a line of the input, so a build log may show names of internal modules.

To report a problem see [SECURITY.md](../SECURITY.md).
