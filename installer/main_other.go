//go:build !windows && !darwin && !macsim

package main

func main() { println("the installer runs on Windows and macOS; see install.go for what it does") }
