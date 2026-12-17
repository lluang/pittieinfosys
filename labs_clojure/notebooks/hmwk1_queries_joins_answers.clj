;; # Homework 1: Data Manipulation, Queries, and Joins (CrossFit Open)
;;
;; *IE 0015 — Clojure (Noj & Clay) version of `hmwk1_QueriesJoinsAnswers.Rmd`*

(ns hmwk1-queries-joins-answers
  {:clay {:quarto {:title "Homework 1: Data Manipulation with Tablecloth (CrossFit Open)"
                   :author "IE 0015"
                   :date "February 12, 2020"}}}
  (:require [tablecloth.api :as tc]
            [fastmath.stats :as stats]
            [scicloj.tableplot.v1.plotly :as plotly]))

;; Load the CrossFit Open athlete datasets present in `../data/`.
;; (Note: The repository includes `2019_opens_athletes.csv` and `2020_opens_athletes.csv`,
;; matching Question 2's comparison of athletes participating in both the 2019 and 2020 Open.)

(def athletes-2019
  (tc/dataset "../data/2019_opens_athletes.csv"
              {:key-fn keyword
               :parser-fn {"competitorid" :string
                           "affiliateid"  :string}}))

(def athletes-2020
  (tc/dataset "../data/2020_opens_athletes.csv"
              {:key-fn keyword
               :parser-fn {"competitorid" :string
                           "affiliateid"  :string}}))

;; ## Question 1 (20 pts): Repeat athletes, affiliates, and rank improvement
;;
;; 1(a) Identify athletes in the main `"Women"` division who participated in both 2019 and 2020.

(def women-2019
  (-> athletes-2019
      (tc/select-rows #(= "Women" (:division %)))
      (tc/select-columns [:competitorid :competitorname :countryoforigincode
                          :affiliateid :affiliatename :overallrank])
      (tc/rename-columns {:overallrank :overallrank-2019
                          :affiliateid :affiliateid-2019
                          :affiliatename :affiliatename-2019})))

(def women-2020
  (-> athletes-2020
      (tc/select-rows #(= "Women" (:division %)))
      (tc/select-columns [:competitorid :affiliateid :affiliatename
                          :countryoforigincode :overallrank])
      (tc/rename-columns {:overallrank :overallrank-2020})))

(def repeat-athletes
  (-> women-2020
      (tc/inner-join women-2019 :competitorid)
      (tc/select-rows #(and (number? (:overallrank-2019 %))
                            (number? (:overallrank-2020 %))))
      (tc/map-columns :improvement [:overallrank-2019 :overallrank-2020]
                      (fn [r19 r20] (- (double r19) (double r20))))))

(tc/head repeat-athletes 6)

;; 1(b) Create a distinct affiliate list from the athlete data (filtered to US affiliates).

(def affiliate-list
  (-> athletes-2020
      (tc/select-rows #(and (= "US" (:countryoforigincode %))
                            (some? (:affiliatename %))
                            (not= "" (:affiliatename %))))
      (tc/select-columns [:affiliateid :affiliatename :countryoforigincode])
      (tc/unique-by [:affiliateid :affiliatename])))

(tc/head affiliate-list 6)

;; 1(c)-(d) Count repeat athletes by affiliate and inspect improvement:

(def athletes-affiliates
  (-> repeat-athletes
      (tc/select-rows #(and (= "US" (:countryoforigincode %))
                            (some? (:affiliatename %))
                            (not= "" (:affiliatename %))))))

(-> athletes-affiliates
    (tc/group-by [:affiliatename])
    (tc/aggregate {:number-repeat-athletes tc/row-count})
    (tc/order-by [:number-repeat-athletes] :desc)
    (tc/head 10))

;; ## Question 2 (10 pts): Top 10 US affiliates — count, average improvement, and SD of improvement

(def top-10-affiliates
  (-> athletes-affiliates
      (tc/group-by [:affiliatename :affiliateid :countryoforigincode])
      (tc/aggregate {:athletes-count  tc/row-count
                     :average-improve #(stats/mean (:improvement %))
                     :sd-improve      #(stats/stddev (:improvement %))})
      (tc/order-by [:athletes-count] :desc)
      (tc/head 10)))

top-10-affiliates

;; ## Question 3 (10 pts): Boxplot of rank improvement for the top 10 affiliates

(def top-10-names (set (:affiliatename top-10-affiliates)))

(def athletes-top-10
  (tc/select-rows athletes-affiliates #(top-10-names (:affiliatename %))))

(-> athletes-top-10
    (plotly/base {:=x :affiliatename
                  :=y :improvement
                  :=title "Rank Improvement in Top 10 US Affiliates (2019 to 2020 CrossFit Open)"
                  :=x-title "Affiliate Name"
                  :=y-title "Improvement in Rank (positive = improved)"})
    (plotly/layer-boxplot))

;; ## Question 4 (10 pts): Deep dive on the #1 affiliate for its head coach

(def top-affiliate-name (first (:affiliatename top-10-affiliates)))

(def top-affiliate-athletes
  (tc/select-rows athletes-top-10 #(= top-affiliate-name (:affiliatename %))))

;; Histogram of improvement for the top affiliate:

(-> top-affiliate-athletes
    (plotly/base {:=x :improvement
                  :=title (str "Improvement in Rank — " top-affiliate-name)
                  :=x-title "Improvement in rank (2019 to 2020)"
                  :=y-title "Number of athletes"})
    (plotly/layer-histogram))

;; Scatterplot comparing 2019 rank vs. 2020 rank:

(-> top-affiliate-athletes
    (plotly/base {:=x :overallrank-2019
                  :=y :overallrank-2020
                  :=title (str "2019 vs 2020 Rank — " top-affiliate-name)
                  :=x-title "Rank in 2019"
                  :=y-title "Rank in 2020"})
    (plotly/layer-point))
