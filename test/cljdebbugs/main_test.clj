(ns cljdebbugs.main-test
  (:require
   [cljdebbugs.main :as sut]
   [cljdebbugs.request :as request]
   [clojure.edn :as edn]
   [clojure.test :as t]))

(t/deftest routes-cli-commands
  (with-redefs [request/get-bugs (fn [url query] [url query])
                request/get-status (fn [url ids] [url (vec ids)])
                request/newest-bugs (fn [url count] [url count])]
    (let [run #(edn/read-string (with-out-str (apply sut/-main %)))]
      (t/is (= [sut/gnu-url {:package "emacs"}] (run ["bugs" "emacs"])))
      (t/is (= [sut/gnu-url ["17" "25"]] (run ["status" "17" "25"])))
      (t/is (= [sut/gnu-url 4] (run ["newest" "4"])))
      (t/is (= [sut/gnu-url ["16469" "71284" "57246"]] (run []))))))

(t/deftest cli-help-and-invalid-arguments-need-no-network
  (let [unexpected (fn [& _] (throw (AssertionError. "Unexpected request")))]
    (with-redefs [request/get-bugs unexpected
                  request/get-status unexpected
                  request/newest-bugs unexpected]
      (t/is (re-find #"Usage: cljdebbugs" (with-out-str (sut/-main "--help"))))
      (doseq [args [["unknown"] ["bugs"] ["bugs" "   "] ["bugs" "emacs" "extra"]
                    ["status"] ["status" "bogus"] ["status" "0"] ["status" "2147483648"]
                    ["newest"] ["newest" "0"] ["newest" "2" "extra"]]]
        (t/is (thrown-with-msg? clojure.lang.ExceptionInfo #"Invalid command arguments"
                                (apply sut/-main args)))))))
