bool solve(TreeNode* root, int target) {
    if (!root) return false;
    target -= root->val;
    if (!root->left && !root->right) return target == 0;
    return solve(root->left, target) || solve(root->right, target);
}
