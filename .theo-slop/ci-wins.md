# CI execution time

The check job in .github/workflows/ci.yml has one cache opportunity. Cache ~/.m2/repository by runner OS and deps.edn hash. Measure restore and save overhead before adoption.

In Codex Cloud with the CI CLI version and Maven Central at repo.maven.apache.org, dependency preparation took 10.538 s with downloads (clojure -P -X:test) and 2.085 s with local artifacts and forced classpath regeneration (clojure -Sforce -P -X:test). The observed difference is 8.453 s per preparation. This single comparison excludes queue time and cache transfer. Net hosted runner savings remain unmeasured.

Test, lint and uberjar each run once. Full history supports the commit count in build.edn. The workflow installs versioned tools, uses release tags, cancels superseded runs by ref and limits the job to 15 minutes. No serial job flag, Nix, Cargo or explicit tool compilation appears. Workflow and action lock remain unchanged.
