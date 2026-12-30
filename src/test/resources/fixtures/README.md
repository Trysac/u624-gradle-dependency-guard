# Fixtures

Each folder holds a small project and the output that Gradle 9.8.2 printed for it. The outputs were
made by running Gradle with this repository's wrapper; only the line ends were set to `\n`. Every
command ran in the folder of the project with `--no-daemon --console=plain`.

| Folder | Command | Shows |
| --- | --- | --- |
| `conflicts` | `gradlew dependencies` | version conflicts and a dynamic version |
| `constraints` | `gradlew dependencies --write-locks` | a platform, constraints, a strict range and the lockfile |
| `modules` | `gradlew :app:dependencies` | a project, a substitution and a module that does not exist |

`report.txt` is the standard output. `constraints/gradle.lockfile` was written by the same run as its
`report.txt`. To make them again after a change of Gradle, run the commands, replace the files and
write the new version above: a test compares it with `gradle/wrapper/gradle-wrapper.properties`.
