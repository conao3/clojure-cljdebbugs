(ns cljdebbugs.request
  (:require
   [babashka.http-client :as http]
   [cljdebbugs.primitive :as primitive]
   [clojure.data.xml :as xml]
   [clojure.string :as str])
  (:import [clojure.lang ExceptionInfo]
           [java.nio.charset StandardCharsets]
           [java.util Base64]
           [javax.xml.stream XMLStreamException]))

(xml/alias-uri 'soap "http://schemas.xmlsoap.org/soap/envelope/")
(xml/alias-uri 'soapenc "http://schemas.xmlsoap.org/soap/encoding/")
(xml/alias-uri 'xsi "http://www.w3.org/2001/XMLSchema-instance")
(xml/alias-uri 's "urn:Debbugs/SOAP")

(defn request [url xml-sexp]
  (http/post url {:headers {:content-type "text/xml; charset=utf-8"
                            :soapaction "\"Debbugs/SOAP\""}
                  :body (primitive/render-xml xml-sexp)}))

(defn- elements [element]
  (filter xml/element? (:content element)))

(defn- children-named [element local-name]
  (filter #(= local-name (name (:tag %))) (elements element)))

(defn- child [element local-name]
  (first (children-named element local-name)))

(defn- element-text [element]
  (some->> (:content element)
           (filter string?)
           (apply str)
           str/trim
           not-empty))

(defn- soap-body [xml-text]
  (when (string? xml-text)
    (let [envelope (xml/parse-str xml-text :support-dtd false)]
      (when (= ::soap/Envelope (:tag envelope))
        (some #(when (= ::soap/Body (:tag %)) %) (elements envelope))))))

(defn- soap-fault [body status cause]
  (when-let [fault (some #(when (= ::soap/Fault (:tag %)) %) (elements body))]
    (let [code (element-text (child fault "faultcode"))
          message (element-text (child fault "faultstring"))]
      (ex-info (if message (str "Debbugs SOAP fault: " message) "Debbugs SOAP fault")
               {:type ::soap-fault :status status :fault-code code :fault-string message}
               cause))))

(defn- response [url request-form response-tag]
  (let [{:keys [status body]}
        (try
          (request url (primitive/envelop request-form))
          (catch ExceptionInfo e
            (let [{:keys [status body]} (ex-data e)]
              (throw (or (when (and (integer? status) (<= 400 status))
                           (try
                             (soap-fault (soap-body body) status e)
                             (catch XMLStreamException _ nil)))
                         e)))))
        envelope-body (soap-body body)]
    (when-let [fault (soap-fault envelope-body status nil)]
      (throw fault))
    (or (some #(when (= response-tag (:tag %)) %) (elements envelope-body))
        (throw (ex-info (str "Missing " (name response-tag) " in the Debbugs SOAP Body")
                        {:type ::unexpected-response :status status :response-tag response-tag})))))

(defn- typed? [element uri local legacy-type]
  (when-let [type (get-in element [:attrs ::xsi/type])]
    (let [[prefix name] (str/split type #":" 2)
          resolved-uri (get-in (xml/element-nss element) [:p->u (if name prefix "")])]
      (if resolved-uri
        (and (= uri resolved-uri) (= local (or name prefix)))
        (= type legacy-type)))))

(defn- soap-array? [element]
  (or (= ::soapenc/Array (:tag element))
      (typed? element "http://schemas.xmlsoap.org/soap/encoding/" "Array" "soapenc:Array")))

(defn- apache-map? [element]
  (typed? element "http://xml.apache.org/xml-soap" "Map" "apachens:Map"))

(defn- nil-element? [element]
  (contains? #{"true" "1"} (get-in element [:attrs ::xsi/nil])))

(defn- base64-element? [element]
  (typed? element "http://www.w3.org/2001/XMLSchema" "base64Binary" "xsd:base64Binary"))

(defn- decode-base64 [^String text]
  (String. (.decode (Base64/getMimeDecoder) text) StandardCharsets/UTF_8))

;; Debbugs sends strings containing non-ASCII characters as base64-encoded UTF-8.
(defn- field-content [element]
  (if (base64-element? element)
    (some-> (element-text element) decode-base64 list)
    (:content element)))

(defn- bug-ids [reply]
  (let [array (or (some #(when (soap-array? %) %) (elements reply))
                  (child reply "Array")
                  reply)]
    (keep element-text (children-named array "item"))))

(defn get-bugs
  "Query Debbugs at url and return a sequence of bug ID strings."
  [url query]
  (bug-ids (response url (primitive/get-bugs query) ::s/get_bugsResponse)))

(defn newest-bugs
  "Return up to amount recently filed bug IDs as strings, in server order."
  [url amount]
  (when-not (and (integer? amount) (<= 1 amount Integer/MAX_VALUE))
    (throw (ex-info "Bug count must be a positive 32-bit integer" {:amount amount})))
  (bug-ids (response url (primitive/newest-bugs amount) ::s/newest_bugsResponse)))

(defn- parse-status-field [field]
  (cond
    (soap-array? field)
    (mapcat field-content (elements field))

    (apache-map? field)
    (into (array-map)
          (keep (fn [entry]
                  (when-let [key (child entry "key")]
                    [(first (field-content key)) (nil-element? (child entry "value"))])))
          (children-named field "item"))

    :else
    (or (field-content field) ())))

(defn- parse-status-item [item]
  (when-let [value (child item "value")]
    (when-not (nil-element? value)
      (into (array-map)
            (map (fn [field] [(keyword (name (:tag field))) (parse-status-field field)]))
            (elements value)))))

(defn get-status
  "Return a sequence of Debbugs status maps for the supplied bug IDs."
  [url ids]
  (if (seq ids)
    (let [reply (response url (primitive/get-status ids) ::s/get_statusResponse)
          status-map (or (some #(when (apache-map? %) %) (elements reply))
                         (child reply "s-gensym3")
                         reply)]
      (keep parse-status-item (children-named status-map "item")))
    ()))
