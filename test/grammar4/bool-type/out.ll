; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

define i64 @main() {
entry:
  %v.a.1 = alloca i1, align 1
  %v.b.2 = alloca i1, align 1
  %v.cmp.4 = alloca i1, align 1
  store i1 true, ptr %v.a.1, align 1
  store i1 false, ptr %v.b.2, align 1
  %t.3 = icmp eq i64 1, 1
  store i1 %t.3, ptr %v.cmp.4, align 1
  ret i64 0
}

