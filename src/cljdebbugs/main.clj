(ns cljdebbugs.main
  (:require
   [cljdebbugs.request :as request]
   [clojure.pprint :as pprint]
   [clojure.string :as str])
  (:gen-class))

(def gnu-url "https://debbugs.gnu.org/cgi/soap.cgi")

(def ^:private usage
  (str/join "\n" ["Usage: cljdebbugs <command> [arguments]"
                  "  bugs <package>       List bugs for a GNU package"
                  "  status <id> [<id>…]  Show status for one or more bugs"
                  "  newest <count>      List the newest bugs"
                  "  --help              Show this help"]))

(defn- positive-int? [s]
  (when-let [n (and s (re-matches #"[0-9]+" s) (parse-long s))]
    (<= 1 n Integer/MAX_VALUE)))

(defn- invalid-command [args]
  (throw (ex-info (str "Invalid command arguments.\n" usage) {:args args})))

(defn -main [& [command arg & more :as args]]
  (case command
    nil (pprint/pprint (request/get-status gnu-url ["16469" "71284" "57246"]))
    ("--help" "-h" "help") (println usage)
    "bugs" (if (and (not (str/blank? arg)) (empty? more))
             (prn (request/get-bugs gnu-url {:package arg}))
             (invalid-command args))
    "status" (let [ids (rest args)]
               (if (and (seq ids) (every? positive-int? ids))
                 (prn (request/get-status gnu-url ids))
                 (invalid-command args)))
    "newest" (if (and (positive-int? arg) (empty? more))
               (prn (request/newest-bugs gnu-url (parse-long arg)))
               (invalid-command args))
    (invalid-command args)))
