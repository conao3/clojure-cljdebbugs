(ns cljdebbugs.request-test
  (:require
   [babashka.http-client :as http]
   [clojure.test :as t]
   [cljdebbugs.primitive :as m.primitive]
   [cljdebbugs.request :as sut]
   [clojure.data.xml :as xml]))

(xml/alias-uri 'soap "http://schemas.xmlsoap.org/soap/envelope/")
(xml/alias-uri 'soapenc "http://schemas.xmlsoap.org/soap/encoding/")
(xml/alias-uri 'xsd "http://www.w3.org/2001/XMLSchema")
(xml/alias-uri 'xsi "http://www.w3.org/2001/XMLSchema-instance")
(xml/alias-uri 's "urn:Debbugs/SOAP")

(def url "https://sample.com/soap")

(t/deftest get-bugs-test
  (with-redefs [sut/request (constantly {:status 200
                                         :body (->> [::s/get_bugsResponse
                                                     {::xsi/type "soapenc:Array"
                                                      ::soapenc/arrayType "xsd:int[3]"}
                                                     [::s/item {::xsi/type "xsd:int"} "16469"]
                                                     [::s/item {::xsi/type "xsd:int"} "71284"]
                                                     [::s/item {::xsi/type "xsd:int"} "57246"]]
                                                    m.primitive/envelop
                                                    xml/sexp-as-element
                                                    xml/emit-str)})]
    (t/is (= ["16469" "71284" "57246"]
             (sut/get-bugs url {:package "emacs"})))))

(t/deftest get-status-test
  (with-redefs [sut/request (constantly {:status 200
                                         :body (->> [::s/get_statusResponse
                                                     [::s/s-gensym3 {::xsi/type "apachens:Map"}
                                                      [::s/item
                                                       [::s/key {::xsi/type "xsd:int"} "16469"]
                                                       [::s/value
                                                        [::s/bug_num {::xsi/type "xsd:int"} "16469"]
                                                        [::s/forwarded {::xsi/type "xsd:string"}]
                                                        [::s/found_versions {::xsi/type "soapenc:Array" ::soapenc/arrayType "xsd:string[2]"}
                                                         [::s/item {::xsi/type "xsd:string"} "24.3.50"]
                                                         [::s/item {::xsi/type "xsd:string"} "28.0.50"]]
                                                        [::s/found {::xsi/type "apachens:Map"}
                                                         [::s/item
                                                          [::s/key {::xsi/type "xsd:str"} "24.3.50"]
                                                          [::s/value {::xsi/nil "true"}]]
                                                         [::s/item
                                                          [::s/key {::xsi/type "xsd:str"} "28.0.50"]
                                                          [::s/value {::xsi/nil "true"}]]]]]
                                                      [::s/item
                                                       [::s/key {::xsi/type "xsd:int"} "71284"]
                                                       [::s/value
                                                        [::s/bug_num {::xsi/type "xsd:int"} "71284"]
                                                        [::s/forwarded {::xsi/type "xsd:string"}]]]]]
                                                    m.primitive/envelop
                                                    xml/sexp-as-element
                                                    xml/emit-str)})]
    (t/is (= [{:bug_num ["16469"]
               :forwarded []
               :found_versions ["24.3.50" "28.0.50"]
               :found {"24.3.50" true "28.0.50" true}}
              {:bug_num ["71284"]
               :forwarded []}]
             (sut/get-status url ["16469" "71284" "57246"])))))

(defn- soap-reply [body]
  (str "<env:Envelope xmlns:env='http://schemas.xmlsoap.org/soap/envelope/'
                       xmlns:db='urn:Debbugs/SOAP'
                       xmlns:enc='http://schemas.xmlsoap.org/soap/encoding/'
                       xmlns:map='http://xml.apache.org/xml-soap'
                       xmlns:schema='http://www.w3.org/2001/XMLSchema-instance'>
          <env:Header><db:item>999</db:item></env:Header>
          <env:Body>" body "</env:Body>
        </env:Envelope>"))

(t/deftest get-bugs-reads-only-the-result-array
  (with-redefs [sut/request (fn [_ _]
                              {:status 200
                               :body (soap-reply "<db:get_bugsResponse>
                                 <enc:Array><item> 17 </item><db:item>25</db:item></enc:Array>
                                 <db:metadata><db:item>888</db:item></db:metadata>
                               </db:get_bugsResponse>")})]
    (t/is (= ["17" "25"] (sut/get-bugs url {:package "emacs"}))))
  (with-redefs [sut/request (constantly {:status 200
                                         :body (soap-reply "<db:get_bugsResponse><enc:Array/></db:get_bugsResponse>")})]
    (t/is (empty? (sut/get-bugs url {:package "emacs"})))))

(t/deftest get-status-handles-formatting-and-namespace-aliases
  (with-redefs [sut/request
                (constantly
                 {:status 200
                  :body (soap-reply "
                    <db:get_statusResponse>
                      <result schema:type='map:Map'>
                        <item>
                          <key>17</key>
                          <value>
                            <bug_num>17</bug_num>
                            <subject>Handle &amp; preserve text</subject>
                            <found_versions schema:type='enc:Array'>
                              <item>1.2</item>
                              <item>1.3</item>
                            </found_versions>
                            <found schema:type='map:Map'>
                              <item><key>1.2</key><value schema:nil='1'/></item>
                              <item><key>1.3</key><value>present</value></item>
                            </found>
                          </value>
                        </item>
                        <item><key>25</key><value schema:nil='true'/></item>
                      </result>
                    </db:get_statusResponse>")})]
    (t/is (= [{:bug_num ["17"]
               :subject ["Handle & preserve text"]
               :found_versions ["1.2" "1.3"]
               :found {"1.2" true "1.3" false}}]
             (sut/get-status url ["17" "25"])))))

(t/deftest get-status-decodes-base64-strings
  (with-redefs [sut/request
                (constantly
                 {:status 200
                  :body (soap-reply "
                    <db:get_statusResponse xmlns:data='http://www.w3.org/2001/XMLSchema'
                                           xmlns:other='urn:other'>
                      <result schema:type='map:Map'>
                        <item>
                          <key>17</key>
                          <value>
                            <subject schema:type='data:base64Binary'>Q2Fm\n                              w6kg4oaSIOaXpeacrA==</subject>
                            <originator schema:type='data:string'>Q2Fmw6k=</originator>
                            <owner schema:type='other:base64Binary'>Q2Fmw6k=</owner>
                            <summary schema:type='data:base64Binary'/>
                            <found_versions schema:type='enc:Array'>
                              <item schema:type='data:base64Binary'>Q2Fmw6k=</item>
                              <item schema:type='data:string'>1.2</item>
                            </found_versions>
                            <found schema:type='map:Map'>
                              <item><key schema:type='data:base64Binary'>Q2Fmw6k=</key><value schema:nil='true'/></item>
                              <item><key>Q2Fmw6k=</key><value>present</value></item>
                              <item><key schema:type='other:base64Binary'>MS4y</key><value>present</value></item>
                            </found>
                          </value>
                        </item>
                      </result>
                    </db:get_statusResponse>")})]
    (t/is (= [{:subject ["Caf\u00e9 \u2192 \u65e5\u672c"]
               :originator ["Q2Fmw6k="]
               :owner ["Q2Fmw6k="]
               :summary []
               :found_versions ["Caf\u00e9" "1.2"]
               :found {"Caf\u00e9" true "Q2Fmw6k=" false "MS4y" false}}]
             (sut/get-status url ["17"])))))

(t/deftest empty-status-does-not-send-a-request
  (with-redefs [sut/request (fn [& _] (throw (AssertionError. "Unexpected request")))]
    (t/is (empty? (sut/get-status url [])))
    (t/is (empty? (sut/get-status url nil)))))

(t/deftest newest-bugs-tests-the-public-http-boundary
  (with-redefs [http/post
                (fn [target {:keys [headers body]}]
                  (t/is (= url target))
                  (t/is (= {:content-type "text/xml; charset=utf-8"
                            :soapaction "\"Debbugs/SOAP\""}
                           headers))
                  (t/is (= (xml/sexp-as-element
                            [::soap/Envelope
                             {::soap/encodingStyle "http://schemas.xmlsoap.org/soap/encoding/"}
                             [::soap/Body
                              [::s/newest_bugs [::s/amount {::xsi/type "xsd:int"} "3"]]]])
                           (xml/parse-str body)))
                  {:status 200
                   :body (soap-reply "<db:newest_bugsResponse>
                     <return schema:type='enc:Array'><item>25</item><item>17</item></return>
                   </db:newest_bugsResponse>")})]
    (t/is (= ["25" "17"] (sut/newest-bugs url 3))))
  (with-redefs [sut/request (fn [& _] (throw (AssertionError. "Unexpected request")))]
    (doseq [count [nil "3" 0 -3 2.5 (inc Integer/MAX_VALUE)]]
      (t/is (thrown-with-msg? clojure.lang.ExceptionInfo #"positive 32-bit integer"
                              (sut/newest-bugs url count))))))

(defn- thrown-data [f]
  (try
    (f)
    nil
    (catch clojure.lang.ExceptionInfo e
      (ex-data e))))

(t/deftest reports-soap-faults-regardless-of-http-status
  (let [body (soap-reply "<env:Fault><faultcode>env:Server</faultcode>
                                      <faultstring>Tracker unavailable</faultstring>
                           </env:Fault>")]
    (doseq [status [200 500]]
      (with-redefs [http/post (fn [& _]
                                (let [response {:status status :body body}]
                                  (if (= 500 status)
                                    (throw (ex-info "HTTP error" response))
                                    response)))]
        (t/is (= {:type ::sut/soap-fault :status status
                  :fault-code "env:Server" :fault-string "Tracker unavailable"}
                 (thrown-data #(sut/get-bugs url {:package "emacs"}))))))))

(t/deftest preserves-non-soap-http-errors
  (doseq [body ["Bad Gateway" "<html><title>Bad Gateway</title></html>"]]
    (let [error (ex-info "HTTP error" {:status 502 :body body})]
      (with-redefs [http/post (fn [& _] (throw error))]
        (t/is (identical? error
                          (try
                            (sut/get-status url ["17"])
                            (catch clojure.lang.ExceptionInfo e e))))))))

(t/deftest wrong-operation-is-not-an-empty-result
  (with-redefs [sut/request (constantly {:status 200 :body (soap-reply "<db:get_statusResponse/>")})]
    (t/is (= {:type ::sut/unexpected-response :status 200 :response-tag ::s/get_bugsResponse}
             (thrown-data #(sut/get-bugs url {:package "emacs"}))))))
