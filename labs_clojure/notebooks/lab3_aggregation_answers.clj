;; # Lab 3: Aggregation
;;
;; *IE 0015 Information Systems Engineering — Clojure (Noj & Clay) version of `Lab3AggregationAnswers.Rmd`*

(ns lab3-aggregation-answers
  {:clay {:quarto {:title "Lab 3: Aggregation"
                   :author "IE 0015 Information Systems Engineering"
                   :date "January 23/24, 2020"}}}
  (:require [tablecloth.api :as tc]
            [tech.v3.datatype.functional :as dfn]
            [scicloj.kindly.v4.kind :as kind]))

;; Load the dataset from the National Survey of Family Growth (NSFG).

(def fem-preg-raw
  (tc/dataset "../data/nsfgFemPreg.csv" {:key-fn keyword}))

(def education
  (tc/dataset
   {:HIEDUC [5 6 7 8 9 10 11 12 13 14 15]
    :education ["9TH GRADE" "10TH GRADE"
                "11TH GRADE" "12TH GRADE"
                "HIGH SCHOOL" "SOME COLLEGE"
                "ASSOCIATE" "BACHELOR"
                "MASTER" "DOCTORATE" "PROFESSIONAL DEGREE"]}))

(def marital
  (tc/dataset
   {:RMARITAL [1 2 3 4 5 6]
    :marital ["MARRIED"
              "LIVING WITH PARTNER"
              "WIDOWED"
              "DIVORCED"
              "SEPARATED"
              "NEVER BEEN MARRIED"]}))

;; ## Question 1
;;
;; The `HIEDUC` and `RMARITAL` fields currently have numeric codes. The `education`
;; and `marital` datasets contain the definitions behind those codes based on the
;; NSFG codebook. Use `tc/left-join` to add columns to `fem-preg` with the actual
;; values of level of education and marital status.
;;
;; **ANSWER**

(def fem-preg
  (-> fem-preg-raw
      (tc/left-join education :HIEDUC)
      (tc/left-join marital :RMARITAL)))

(-> fem-preg
    (tc/select-columns [:HIEDUC :education :RMARITAL :marital :BFEEDWKS])
    (tc/head 10))

;; ## Question 2
;;
;; Using the female pregnancy data, create a table that shows the distribution of
;; respondents by level of education using Tablecloth grouping and aggregation.
;;
;; **ANSWER**

(-> fem-preg
    (tc/group-by [:education])
    (tc/aggregate {:count tc/row-count})
    (tc/order-by [:count] :desc))

;; Alternative solution using Clojure's `frequencies`:

(-> (->> (:education fem-preg)
         frequencies
         (map (fn [[k v]] {:education k :count v}))
         tc/dataset)
    (tc/order-by [:count] :desc))

;; ## Question 3
;;
;; Find the mean number of weeks of breastfeeding by level of education of the mother.
;;
;; i. Create a dataset that only includes women who have completed breastfeeding
;;    (remove `nil`, `994`, and `995` based on the `BFEEDWKS` field).
;; ii. Create a table that reports the mean number of weeks of breastfeeding by
;;     level of education of the mother.
;;
;; **ANSWER**

(def excluded-bfeedwks #{nil 994 995})

(def complete-bf
  (-> fem-preg
      (tc/select-rows (fn [row]
                        (let [v (:BFEEDWKS row)]
                          (and (some? v)
                               (not (excluded-bfeedwks v))))))))

(-> complete-bf
    (tc/group-by [:education])
    (tc/aggregate {:avgweeks #(dfn/mean (:BFEEDWKS %))})
    (tc/order-by [:avgweeks] :desc))

;; ## Question 4
;;
;; Breastfeeding compared to education and marital status:
;;
;; i. Find the average number of weeks of breastfeeding based on `education` and `marital`.
;; ii. Comment on your results over questions 3 and 4 in light of CDC/AAP (6 months exclusive,
;;     1 year+ with complementary food) and WHO (6 months exclusive, 2 years+ with complementary food)
;;     recommendations.
;;
;; **ANSWER**

(-> complete-bf
    (tc/group-by [:education :marital])
    (tc/aggregate {:avgweeks #(dfn/mean (:BFEEDWKS %))})
    (tc/order-by [:education :marital]))

;; **Discussion:** Higher education generally corresponds to a higher average number of weeks
;; of breastfeeding, though even higher-education groups often average below the 1-year (52-week)
;; AAP/CDC guideline. Across marital statuses, respondents living with a partner tend to report
;; fewer weeks of breastfeeding compared to married respondents.
