# One-time setup script to initialize the Julia environment in labs_julia/
# Run from labs_julia/:  julia setup.jl

using Pkg

Pkg.activate(@__DIR__)

pkgs = [
    "DataFrames",
    "TidierData",
    "AlgebraOfGraphics",
    "CairoMakie",
    "CSV",
    "Distributions",
    "GLM",
    "HypothesisTests",
    "StatsBase",
    "Downloads",
]

println("Installing Julia packages into $(@__DIR__)...")
Pkg.add(pkgs)
Pkg.instantiate()
println("Done! You can now render the book with: quarto render")
