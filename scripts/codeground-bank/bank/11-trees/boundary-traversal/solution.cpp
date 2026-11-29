static bool isLeaf(TreeNode* n) { return !n->left && !n->right; }

void leaves(TreeNode* n, vector<int>& out) {
    if (!n) return;
    if (isLeaf(n)) { out.push_back(n->val); return; }
    leaves(n->left, out);
    leaves(n->right, out);
}

vector<int> solve(TreeNode* root) {
    vector<int> res{root->val};
    if (isLeaf(root)) return res;
    for (TreeNode* n = root->left; n && !isLeaf(n); n = n->left ? n->left : n->right) res.push_back(n->val);
    leaves(root->left, res);
    leaves(root->right, res);
    vector<int> right;
    for (TreeNode* n = root->right; n && !isLeaf(n); n = n->right ? n->right : n->left) right.push_back(n->val);
    res.insert(res.end(), right.rbegin(), right.rend());
    return res;
}
