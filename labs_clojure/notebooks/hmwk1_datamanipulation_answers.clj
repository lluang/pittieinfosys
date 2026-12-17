;; # Homework 1: Data Manipulation
;;
;; *IE 0015 — Clojure (Noj & Clay) version of `hmwk1_DatamanipulationAnswers.Rmd`*

(ns hmwk1-datamanipulation-answers
  {:clay {:quarto {:title "Homework 1: Data Manipulation"
                   :author "IE 0015"
                   :date "February 14, 2018"}}}
  (:require [clojure.string :as str]
            [tablecloth.api :as tc]
            [tech.v3.datatype.functional :as dfn]
            [scicloj.metamorph.ml.rdatasets :as rdatasets]
            [scicloj.kindly.v4.kind :as kind]))

;; Load the `who` and `population` Tuberculosis datasets via `rdatasets`.

(def who (rdatasets/tidyr-who))
(def population (rdatasets/tidyr-population))

(tc/tail who 6)
(tc/tail population 6)

;; ## Question 1 (4 pts): Tidy the `who` dataset (years > 2010)
;;
;; Pivot all diagnosis/gender/age columns into `:subgroup` and `:cases`.
;;
;; **ANSWER**

(def subgroup-cols
  (->> (tc/column-names who)
       (filter #(str/starts-with? (name %) "new"))
       vec))

(def who-new
  (-> who
      (tc/select-rows #(> (:year %) 2010))
      (tc/select-columns (into [:country :iso-2 :iso-3 :year] subgroup-cols))))

(def tidy-who
  (tc/pivot->longer who-new subgroup-cols
                    {:target-columns :subgroup
                     :value-column-name :cases}))

(tc/tail tidy-who 20)

;; ## Question 2 (10 pts): Parse `diagnosismode`, `gender`, and `agerange` from `subgroup`
;;
;; Rules:
;; 1. Strip the leading `"new"` prefix (and optional `"_"`).
;; 2. Split on `"_"` to obtain `[diagnosismode gender+age]`.
;; 3. First character of the last token is `gender` (`"m"` or `"f"`), remainder is `agerange`.
;;
;; ### 2(a) Process Map
;;
;; **ANSWER**

(kind/mermaid
 "flowchart TD
    A[\"Read subgroup column value (e.g. new_sp_m2534 or newrel_f014)\"] --> B[\"Strip leading 'new' and optional '_' prefix\"]
    B --> C[\"Split string on '_' into [mode, gender+age]\"]
    C --> D[\"First token -> diagnosismode (sp, sn, ep, or rel)\"]
    C --> E[\"Last token -> gender+age string\"]
    E --> F[\"First character -> gender (m or f)\"]
    E --> G[\"Remaining characters -> agerange\"]
    D --> H[\"Add diagnosismode, gender, agerange columns to tidy-who\"]
    F --> H
    G --> H")

(defn parse-subgroup [s]
  (let [raw   (if (keyword? s) (name s) (str s))
        clean (str/replace raw #"^new[-_]?" "")
        parts (str/split clean #"[-_]")]
    (if (= 3 (count parts))
      ;; e.g. "sp-m-014" or "rel-f-65"
      {:diagnosismode (nth parts 0)
       :gender        (nth parts 1)
       :agerange      (nth parts 2)}
      ;; fallback for "sp_m014"
      (let [ga (last parts)]
        {:diagnosismode (first parts)
         :gender        (subs ga 0 1)
         :agerange      (subs ga 1)}))))

(def tidy-who-parsed
  (let [parsed (mapv parse-subgroup (:subgroup tidy-who))]
    (tc/add-columns tidy-who
                    {:diagnosismode (mapv :diagnosismode parsed)
                     :gender        (mapv :gender parsed)
                     :agerange      (mapv :agerange parsed)})))

(-> tidy-who-parsed
    (tc/select-columns [:country :iso-3 :year :agerange :gender :diagnosismode :cases])
    (tc/head 10))

;; ## Question 3 (6 pts): Annual TB diagnosis rate per 100,000 by country & diagnosis mode (2011–2013)
;;
;; ### 3(a) Process Map
;;
;; **ANSWER**

(kind/mermaid
 "flowchart TD
    A[\"Start with tidy-who-parsed\"] --> B[\"Group by country, iso3, year, diagnosismode\"]
    B --> C[\"Summarize newcases = sum(cases) ignoring nils\"]
    C --> D[\"Left join population on (country, year)\"]
    D --> E[\"Compute rate = newcases / population * 100,000\"]
    E --> F[\"Order by country, year, diagnosismode and display last 15 rows\"]")

(-> tidy-who-parsed
    (tc/group-by [:country :iso-3 :year :diagnosismode])
    (tc/aggregate {:newcases #(dfn/sum (remove nil? (:cases %)))})
    (tc/left-join population [:country :year])
    (tc/map-columns :rate [:newcases :population]
                    (fn [c p]
                      (when (and (number? c) (number? p) (pos? p))
                        (* (/ (double c) (double p)) 100000.0))))
    (tc/order-by [:country :year :diagnosismode])
    (tc/tail 15))

;; Alternative aggregated across all diagnosis modes:

(-> tidy-who-parsed
    (tc/group-by [:country :year])
    (tc/aggregate {:newcases #(dfn/sum (remove nil? (:cases %)))})
    (tc/left-join population [:country :year])
    (tc/map-columns :rate [:newcases :population]
                    (fn [c p]
                      (when (and (number? c) (number? p) (pos? p))
                        (* (/ (double c) (double p)) 100000.0))))
    (tc/order-by [:country :year])
    (tc/tail 15))
