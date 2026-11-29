vector<int> solve(int a, int b) {
    int x = a, y = b;
    while (y) { int t = x % y; x = y; y = t; }
    return {x, (int)((long long)a / x * b)};
}
