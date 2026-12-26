# Stage 2 independent disproof

Reviewed all six audit artifacts at `1458124aaa4896dc12aeaf0e708b52a30f795942`, all three source namespaces and all four test files. The three numbered findings yielded **2 survived, 1 disproved, 0 vetoed**. Supplementary leads are counted separately.

OpenJDK 21, Clojure 1.12.8, data.xml 0.2.0-alpha11 and http-client 0.4.27. With the CLI unavailable, I invoked cljdebbugs.test-runner/run through clojure.main. All 18 tests and 51 assertions passed. Runtime ns-publics matched the 12 recorded names. No API changes are proposed. No fixed sleeps or cancellation victims were present.

## 1. Encoded map keys stay encoded (survived)

`src/cljdebbugs/request.clj:127`

I stubbed request with a get_statusResponse using bound XML Schema and Apache Map aliases. For bug 17, I put Q2Fmw6k= typed as base64Binary in both found_versions and a found key with a nil value. A plain key 1.2 had a present value. Public get-status returned :found_versions ("Caf\u00e9") but :found {"Q2Fmw6k=" true, "1.2" false}. A consumer looking up the returned version in found misses its entry. The status CLI prints this map directly.

Both WSDLs declare integer map keys for the outer bug lookup. The nested status payload is anyType, and request tests already require string version keys. README.md:68-71 documents UTF-8 decoding. The scalar and array branches use field-content while the nested map takes raw content. Limit any correction to typed nested keys. Preserve plain strings (even base64-looking ones), namespace checks and the nil flags. This is a synthetic response, with no claim about live frequency.

## 2. Array metadata is a stringified map (survived)

`test/cljdebbugs/request_test.clj:21`

I captured xml/emit-str during request-test/get-bugs-test. The response has xsi:type="soapenc:Array" and a soapenc:Array attribute containing printed Clojure map syntax with escaped quotes. It lacks soapenc:arrayType="xsd:int[3]". This is a concrete fixture error. The assertion still checks three IDs in order because request.clj/bug-ids falls back to direct item children. Keep that coverage and the separate nested-array test. Only the fixture attribute needs correction.

## 3. Two inputs share one expected XML tree (disproved)

`test/cljdebbugs/primitive_test.clj:35-58`

The expected four nodes match, but primitive.clj/get-bugs wraps scalar severity and iterates a singleton vector through different coll? branches. Both exercise serialization and parsing. The two-value case also checks repeated keys. Sharing the expected tree saves a few literal lines with no demonstrated correctness or meaningful runtime gain. Keep both assertions.

## Supplementary leads

### 10wh.md (vetoed)

The supplied benchmark reproduced a 5.108x geometric mean construction speedup for 50,000 values (256 MiB heap, four warmups, twelve measured pairs). It excludes XML and HTTP. The proposed reduce-kv breaks [[:package "emacs"] [:severity "normal"]]. The current primitive emits four ordered nodes. The candidate calls name on an integer vector index and throws ClassCastException. Public request/get-bugs forwards query unchanged. The CLI's single package map would hide this regression.

### ci-wins.md (disproved)

The check job runs test, lint and build once each. Cold downloads versus already local artifacts omit hosted cache transfer and save costs. There is no verified net CI gain. Keep full history for build.edn commit-count and leave the workflow and lock untouched.
