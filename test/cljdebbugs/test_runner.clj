(ns cljdebbugs.test-runner
  (:require
   [cljdebbugs.main-test]
   [cljdebbugs.primitive-test]
   [cljdebbugs.request-test]
   [clojure.test :as test]))

(defn run [_]
  (let [{:keys [fail error] :as summary}
        (test/run-tests 'cljdebbugs.main-test
                        'cljdebbugs.primitive-test
                        'cljdebbugs.request-test)]
    (when (pos? (+ fail error))
      (throw (ex-info "Tests failed" summary)))
    summary))
