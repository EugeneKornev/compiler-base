; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

define i64 @main() {
entry:
  %t.1 = call i64 @helper(i64 5)
  ret i64 %t.1
}

define i64 @helper(i64 %0) {
entry:
  %v.x.2 = alloca i64, align 8
  store i64 %0, ptr %v.x.2, align 8
  %t.3 = load i64, ptr %v.x.2, align 8
  %t.4 = add i64 %t.3, 1
  ret i64 %t.4
}

