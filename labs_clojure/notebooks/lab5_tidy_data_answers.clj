;; # Lab 5: Tidy Data in Clojure
;;
;; *IE 0015 — Clojure (Noj & Clay) version of `Lab5TidyDataAnswers.Rmd`*

(ns lab5-tidy-data-answers
  {:clay {:quarto {:title "Lab 5: Tidy Data"
                   :author "IE 0015"
                   :date "February 6/7, 2020"}}}
  (:require [tablecloth.api :as tc]
            [tech.v3.datatype.functional :as dfn]
            [scicloj.metamorph.ml.rdatasets :as rdatasets]
            [scicloj.kindly.v4.kind :as kind]))

;; Load the `who` and `population` Tuberculosis datasets (originally from R's `tidyr` package)
;; via `scicloj.metamorph.ml.rdatasets`.

(def who (rdatasets/tidyr-who))
(def population (rdatasets/tidyr-population))

(tc/tail who 6)
(tc/tail population 6)

;; ## Question 1 (2 pts)
;;
;; a. **Single observation:** The number of TB cases within a specific age range and gender
;;    in a single country in a single year.
;; b. **Why not tidy:** Each row in `who` contains multiple columns representing values of
;;    variables (diagnosis type, gender, and age range) rather than one observation per row.
;; c. **Why organized this way:** Wide format lets a human reader inspect all subgroups for a
;;    country and year on one row.
;; d. **Steps to tidy:** Pivot (gather / `tc/pivot->longer`) the subgroup columns into a
;;    key-value pair (`genderage`, `cases`).

(kind/mermaid
 "flowchart TD
    A[\"Load wide WHO dataset\"] --> B[\"Select country, iso3, year, and new_sp_* columns\"]
    B --> C[\"Pivot longer: collapse new_sp_* column names into genderage and values into cases\"]
    C --> D[\"Order rows by country and year\"]
    D --> E[\"Output tidy-who dataset\"]")

;; ## Question 2 (4 pts): Tidy data & annual rates
;;
;; Select only the columns corresponding to new positive pulmonary smears (`new_sp_*`).

(def sp-cols
  [:new-sp-m-014 :new-sp-m-1524 :new-sp-m-2534 :new-sp-m-3544
   :new-sp-m-4554 :new-sp-m-5564 :new-sp-m-65
   :new-sp-f-014 :new-sp-f-1524 :new-sp-f-2534 :new-sp-f-3544
   :new-sp-f-4554 :new-sp-f-5564 :new-sp-f-65])

(def who-new-sp
  (tc/select-columns who (into [:country :iso-3 :year] sp-cols)))

;; ### 2(a) Pivot longer into `tidy-who` and display the last 6 rows

(def tidy-who
  (-> who-new-sp
      (tc/pivot->longer sp-cols {:target-columns :genderage
                                 :value-column-name :cases})
      (tc/order-by [:country :year])))

(tc/tail tidy-who 6)

;; ### 2(b)-(c) Annual rate of positive pulmonary smears per million (2010–2012)

(kind/mermaid
 "flowchart TD
    A[\"Start with tidy-who\"] --> B[\"Filter rows where year in (2010, 2011, 2012)\"]
    B --> C[\"Group by country, iso3, year\"]
    C --> D[\"Summarize spcases = sum(cases) ignoring nils\"]
    D --> E[\"Left join population on (country, year)\"]
    E --> F[\"Compute sprate = spcases / population * 1,000,000\"]
    F --> G[\"Order by country, year and inspect last 9 rows\"]")

(def rate-sp
  (-> tidy-who
      (tc/select-rows #(#{2010 2011 2012} (:year %)))
      (tc/group-by [:country :iso-3 :year])
      (tc/aggregate {:spcases #(dfn/sum (remove nil? (:cases %)))})
      (tc/left-join population [:country :year])
      (tc/map-columns :sprate [:spcases :population]
                      (fn [c p]
                        (when (and (number? c) (number? p) (pos? p))
                          (* (/ (double c) (double p)) 1000000.0))))
      (tc/order-by [:country :year])))

(tc/tail rate-sp 9)

;; ## Question 3 (4 pts): Wide table with one row per country (2010, 2011, 2012)
;;
;; Pivot wider (`tc/pivot->wider`) so each country has one row and columns for 2010, 2011, and 2012.

(kind/mermaid
 "flowchart TD
    A[\"Start with rate-sp (country, iso3, year, sprate)\"] --> B[\"Select country, iso3, year, sprate\"]
    B --> C[\"Pivot wider: spread year values into columns (2010, 2011, 2012) with sprate values\"]
    C --> D[\"Order by country and display last 6 rows\"]")

(-> rate-sp
    (tc/select-columns [:country :iso-3 :year :sprate])
    (tc/pivot->wider :year :sprate)
    (tc/order-by [:country])
    (tc/tail 6))
