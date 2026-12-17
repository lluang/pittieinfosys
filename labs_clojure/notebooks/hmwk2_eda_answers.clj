;; # Homework 2: Exploratory Data Analysis (ASEAN Tuberculosis)
;;
;; *IE 0015 — Clojure (Noj & Clay) version of `hmwk2_edaAnswers.Rmd`*

(ns hmwk2-eda-answers
  {:clay {:quarto {:title "Homework 2: Exploratory Data Analysis"
                   :author "IE 0015"
                   :date "March 21, 2018"}}}
  (:require [clojure.string :as str]
            [tablecloth.api :as tc]
            [tech.v3.datatype.functional :as dfn]
            [scicloj.metamorph.ml.rdatasets :as rdatasets]
            [scicloj.tableplot.v1.plotly :as plotly]
            [scicloj.kindly.v4.kind :as kind]))

;; Load `who` and `population` via `rdatasets`.

(def who (rdatasets/tidyr-who))
(def population (rdatasets/tidyr-population))

(def subgroup-cols
  (->> (tc/column-names who)
       (filter #(str/starts-with? (name %) "new"))
       vec))

(def tidy-who
  (-> who
      (tc/select-columns (into [:country :iso-2 :year] subgroup-cols))
      (tc/pivot->longer subgroup-cols
                        {:target-columns :subgroup
                         :value-column-name :cases})))

;; ## Question 1 (1 pt): Subset to the 10 ASEAN countries
;;
;; Brunei (`BN`), Cambodia (`KH`), Indonesia (`ID`), Laos (`LA`), Malaysia (`MY`),
;; Myanmar (`MM`), Philippines (`PH`), Singapore (`SG`), Thailand (`TH`), Vietnam (`VN`).
;;
;; **ANSWER**

(def asean-iso2 #{"BN" "KH" "ID" "LA" "MY" "MM" "PH" "SG" "TH" "VN"})

(def who-asean-raw
  (tc/select-rows tidy-who #(asean-iso2 (:iso-2 %))))

;; ## Question 2 (12 pts): Parse diagnosis mode, gender, age range & plot TB rates across ASEAN
;;
;; ### 2(a) Process Map
;;
;; **ANSWER**

(kind/mermaid
 "flowchart TD
    A[\"Start with who-asean (filtered to 10 ASEAN ISO2 codes)\"] --> B[\"Parse subgroup into diagnosismode, gender, agerange\"]
    B --> C[\"Filter rows where 2000 < year < 2012\"]
    C --> D[\"Group by country, iso2, year\"]
    D --> E[\"Summarize newcases = sum(cases) ignoring nils\"]
    E --> F[\"Left join population on (country, year)\"]
    F --> G[\"Compute rate = newcases / population * 100,000\"]
    G --> H[\"Plot multi-line and small-multiple time series by iso2\"]")

(def diagnosis-labels
  {"sp"  "Smear-Positive Pulmonary"
   "sn"  "Smear-Negative Pulmonary"
   "ep"  "Extrapulmonary"
   "rel" "Relapse"})

(defn parse-subgroup [s]
  (let [raw   (if (keyword? s) (name s) (str s))
        clean (str/replace raw #"^new[-_]?" "")
        parts (str/split clean #"[-_]")]
    (if (= 3 (count parts))
      {:diagnosismode (get diagnosis-labels (nth parts 0) (nth parts 0))
       :gender        (nth parts 1)
       :agerange      (nth parts 2)}
      (let [mode (first parts)
            ga   (last parts)]
        {:diagnosismode (get diagnosis-labels mode mode)
         :gender        (subs ga 0 1)
         :agerange      (subs ga 1)}))))

(def who-asean
  (let [parsed (mapv parse-subgroup (:subgroup who-asean-raw))]
    (tc/add-columns who-asean-raw
                    {:diagnosismode (mapv :diagnosismode parsed)
                     :gender        (mapv :gender parsed)
                     :agerange      (mapv :agerange parsed)})))

(def asean-rates
  (-> who-asean
      (tc/select-rows #(and (> (:year %) 2000) (< (:year %) 2012)))
      (tc/group-by [:country :iso-2 :year])
      (tc/aggregate {:newcases #(dfn/sum (remove nil? (:cases %)))})
      (tc/left-join population [:country :year])
      (tc/map-columns :rate [:newcases :population]
                      (fn [c p]
                        (when (and (number? c) (number? p) (pos? p))
                          (* (/ (double c) (double p)) 100000.0))))
      (tc/order-by [:iso-2 :year])))

;; Visualization 1: Multi-line time series of TB diagnosis rates across ASEAN nations:

(-> asean-rates
    (plotly/base {:=x :year
                  :=y :rate
                  :=color :iso-2
                  :=title "Annual TB Diagnosis Rate per 100,000 in ASEAN Countries (2001–2011)"
                  :=x-title "Year"
                  :=y-title "Rate per 100,000"})
    (plotly/layer-line)
    (plotly/layer-point))

;; Visualization 2: Small-multiple time series (one panel per ASEAN country):

(kind/fragment
 (for [iso (sort asean-iso2)]
   (-> asean-rates
       (tc/select-rows #(= iso (:iso-2 %)))
       (plotly/base {:=x :year
                     :=y :rate
                     :=title (str "TB Rate per 100,000 — " iso)
                     :=x-title "Year"
                     :=y-title "Rate per 100,000"})
       (plotly/layer-line))))

;; ## Question 3 (12 pts): Diagnosis modes over time by ASEAN country
;;
;; ### 3(a) Process Map
;;
;; **ANSWER**

(kind/mermaid
 "flowchart TD
    A[\"Start with who-asean (with full diagnosis mode labels)\"] --> B[\"Filter rows where 2000 < year < 2012\"]
    B --> C[\"Group by country, iso2, diagnosismode, year\"]
    C --> D[\"Summarize newcases = sum(cases) ignoring nils\"]
    D --> E[\"Left join population on (country, year)\"]
    E --> F[\"Compute rate = newcases / population * 100,000\"]
    F --> G[\"Plot time series and stacked bar charts comparing diagnosis modes\"]")

(def asean-modes
  (-> who-asean
      (tc/select-rows #(and (> (:year %) 2000) (< (:year %) 2012)))
      (tc/group-by [:country :iso-2 :diagnosismode :year])
      (tc/aggregate {:newcases #(dfn/sum (remove nil? (:cases %)))})
      (tc/left-join population [:country :year])
      (tc/map-columns :rate [:newcases :population]
                      (fn [c p]
                        (when (and (number? c) (number? p) (pos? p))
                          (* (/ (double c) (double p)) 100000.0))))
      (tc/order-by [:iso-2 :diagnosismode :year])))

;; Visualization 3(a): Line + point plots of diagnosis modes per country:

(kind/fragment
 (for [iso (sort asean-iso2)]
   (-> asean-modes
       (tc/select-rows #(= iso (:iso-2 %)))
       (plotly/base {:=x :year
                     :=y :rate
                     :=color :diagnosismode
                     :=title (str "TB Rate by Diagnosis Mode — " iso)
                     :=x-title "Year"
                     :=y-title "Rate per 100,000"})
       (plotly/layer-line)
       (plotly/layer-point))))

;; Visualization 3(b): Stacked bar chart of diagnosis modes for Thailand (`TH`) as an example:

(-> asean-modes
    (tc/select-rows #(= "TH" (:iso-2 %)))
    (plotly/base {:=x :year
                  :=y :rate
                  :=color :diagnosismode
                  :=title "TB Diagnosis Mode Composition Over Time — Thailand (TH)"
                  :=x-title "Year"
                  :=y-title "Rate per 100,000"})
    (plotly/layer-bar))
