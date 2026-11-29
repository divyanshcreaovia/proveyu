long long solve(int a, int b) {
    if (b == 0) return 1;
    long long result = (long long)a * solve(a, b - 1);
    return result;
}
