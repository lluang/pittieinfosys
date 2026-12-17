;; # Lab 4: Flow Charts and Writing Functions
;;
;; *IE 0015 Information Systems — Clojure (Noj & Clay) version of `lab4ProcessMapsAndFunctionsAnswers.Rmd`*

(ns lab4-process-maps-and-functions-answers
  {:clay {:quarto {:title "Lab 4: Flow Charts and Writing Functions"
                   :author "IE 0015 Information Systems"
                   :date "January 2019"}}}
  (:require [tablecloth.api :as tc]
            [tech.v3.datatype.functional :as dfn]
            [fastmath.random :as r]
            [scicloj.tableplot.v1.plotly :as plotly]
            [scicloj.kindly.v4.kind :as kind]))

;; A common problem in supply chain management is the **newsvendor problem**.
;; The vendor purchases inventory at the beginning of a period, then sales occur during that period.
;; If demand exceeds inventory, excess demand is lost. If inventory exceeds demand, leftover units
;; are sold at salvage value.
;;
;; Suppose demand for red winter coats is normally distributed with mean 5000 and standard deviation 1000.
;; Cost = $50, Price = $150, Salvage = $40.

;; ## Question 1 (3 pts): Newsvendor profit function
;;
;; i. Write a function taking `cost`, `price`, `salvage`, `inventory`, and `demand` to calculate profit.
;; ii. Create and run two test cases (demand > inventory and demand < inventory).
;;
;; **ANSWER**

(defn newsvendor-profit
  "Calculates seasonal profit for a newsvendor given unit cost, sales price,
  salvage value, purchased inventory, and realized demand."
  [cost price salvage inventory demand]
  (if (> inventory demand)
    (+ (* (- price cost) demand)
       (* (- salvage cost) (- inventory demand)))
    (* (- price cost) inventory)))

;; Test cases with easy numbers (`price = 10`, `cost = 5`, `salvage = 3`):

{:shortage-case (newsvendor-profit 5 10 3 10 20)
 :excess-case   (newsvendor-profit 5 10 3 20 10)}

;; ## Question 2 (1 pt): Demand quantiles
;;
;; Generate a sequence of 99 values representing the 1st through 99th quantiles of the
;; Normal(mean = 5000, sd = 1000) demand distribution. Print the first and last 6 values.
;;
;; **ANSWER**

(def demand-dist (r/distribution :normal {:mu 5000.0 :sd 1000.0}))

(def points (map #(/ % 100.0) (range 1 100)))

(def demand-quantiles
  (mapv #(r/icdf demand-dist %) points))

{:first-6 (take 6 demand-quantiles)
 :last-6  (take-last 6 demand-quantiles)}

;; ## Question 3 (6 pts): Calculate average profit across inventory levels
;;
;; a. Process map:
;;    1. Create sequence of inventory levels (3000 to 7000 in increments of 250).
;;    2. Create sequence of demand quantiles.
;;    3. For each inventory level, calculate profit across all demand quantiles.
;;    4. Compute the average profit for that inventory level.
;;    5. Store the pair `(inventory-level, avg-profit)`.
;;    6. Plot average profit vs. inventory level and find the inventory level maximizing profit.

(kind/mermaid
 "flowchart TD
    A[\"Generate inventory levels: 3000 to 7000 by 250\"] --> B[\"Generate 99 Normal(5000, 1000) demand quantiles\"]
    B --> C[\"Select next inventory level I\"]
    C --> D[\"For each demand quantile d, compute newsvendor-profit(cost, price, salvage, I, d)\"]
    D --> E[\"Compute mean profit across all 99 demand levels\"]
    E --> F[\"Record (I, avg-profit)\"]
    F --> G{\"More inventory levels?\"}
    G -->|Yes| C
    G -->|No| H[\"Plot avg-profit vs inventory level\"]
    H --> I[\"Select inventory level with maximum avg-profit\"]")
;;
;; b. Implementation with `cost = 20`, `price = 40`, `salvage = 10`:
;;
;; **ANSWER**

(def newsvendor-avg-profit
  (let [cost 20
        price 40
        salvage 10
        inventory-levels (range 3000 7001 250)]
    (tc/dataset
     (for [inv inventory-levels]
       {:inventory-level inv
        :avg-profit (dfn/mean (map #(newsvendor-profit cost price salvage inv %)
                                   demand-quantiles))}))))

newsvendor-avg-profit

;; Inventory level with maximum expected profit:

(-> newsvendor-avg-profit
    (tc/order-by [:avg-profit] :desc)
    (tc/head 1))

;; Plot of average profit vs. inventory level:

(-> newsvendor-avg-profit
    (plotly/base {:=x :inventory-level
                  :=y :avg-profit
                  :=title "Newsvendor Average Profit by Inventory Level"
                  :=x-title "Inventory Level"
                  :=y-title "Average Profit ($)"})
    (plotly/layer-point)
    (plotly/layer-line))
