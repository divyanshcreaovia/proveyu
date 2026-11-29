vector<int> res;

// add the nodes d edges below n
void down(TreeNode* n, int d) {
    if (!n || d < 0) return;
    if (d == 0) { res.push_back(n->val); return; }
    down(n->left, d - 1);
    down(n->right, d - 1);
}

// returns the distance from n to the target node if the target is in n's subtree, else -1
int find(TreeNode* n, int target, int k) {
    if (!n) return -1;
    if (n->val == target) { down(n, k); return 0; }
    int l = find(n->left, target, k);
    if (l >= 0) {
        if (l + 1 == k) res.push_back(n->val);
        else down(n->right, k - l - 2);
        return l + 1;
    }
    int r = find(n->right, target, k);
    if (r >= 0) {
        if (r + 1 == k) res.push_back(n->val);
        else down(n->left, k - r - 2);
        return r + 1;
    }
    return -1;
}

vector<int> solve(TreeNode* root, int target, int k) {
    res.clear();
    find(root, target, k);
    sort(res.begin(), res.end());
    return res;
}
