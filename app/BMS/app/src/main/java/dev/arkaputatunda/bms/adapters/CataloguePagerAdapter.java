package dev.arkaputatunda.bms.adapters;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import dev.arkaputatunda.bms.fragments.ProductsFragment;
import dev.arkaputatunda.bms.fragments.ServicesFragment;

public class CataloguePagerAdapter extends FragmentStateAdapter {

    public CataloguePagerAdapter(@NonNull FragmentActivity activity) {
        super(activity);
    }

    @NonNull
    @Override
    public Fragment createFragment(int position) {
        if (position == 0) {
            return new ProductsFragment();
        }
        return new ServicesFragment();
    }

    @Override
    public int getItemCount() {
        return 2;
    }
}

