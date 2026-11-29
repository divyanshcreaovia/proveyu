vector<int> solve(vector<int>& nums, int k) {
    vector<int> a = nums;  // insertion sort: O(n k)
    for (int i = 1; i < (int)a.size(); i++) {
        int x = a[i], j = i - 1;
        while (j >= 0 && a[j] > x) { a[j + 1] = a[j]; j--; }
        a[j + 1] = x;
    }
    return a;
}
