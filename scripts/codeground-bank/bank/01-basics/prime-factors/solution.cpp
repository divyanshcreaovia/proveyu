vector<int> solve(int n) {
    vector<int> f;
    while (n % 2 == 0) { f.push_back(2); n /= 2; }
    for (int i = 3; i <= n / i; i += 2)
        while (n % i == 0) { f.push_back(i); n /= i; }
    if (n > 1) f.push_back(n);
    return f;
}
