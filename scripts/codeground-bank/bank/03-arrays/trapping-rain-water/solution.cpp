int solve(vector<int>& height) {
    int n = height.size();
    vector<int> left(n), right(n);
    for (int i = 0; i < n; i++) left[i] = max(i ? left[i - 1] : 0, height[i]);
    for (int i = n - 1; i >= 0; i--) right[i] = max(i + 1 < n ? right[i + 1] : 0, height[i]);
    long long water = 0;
    for (int i = 0; i < n; i++) water += min(left[i], right[i]) - height[i];
    return (int)water;
}
