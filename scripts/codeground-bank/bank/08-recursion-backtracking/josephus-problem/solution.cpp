static int last(int n, int k) {  // 0-based survivor
    if (n == 1) return 0;
    return (last(n - 1, k) + k) % n;
}

int solve(int n, int k) {
    return last(n, k) + 1;
}
