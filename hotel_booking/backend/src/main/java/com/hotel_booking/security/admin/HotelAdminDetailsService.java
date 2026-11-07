package com.hotel_booking.security.admin;

import com.hotel_booking.repository.AdminRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service("adminDetailsService") // 两个实现必须命名
@RequiredArgsConstructor
public class HotelAdminDetailsService implements UserDetailsService {
    private final AdminRepository adminRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return adminRepository.findByUserName(username)
                .map(HotelAdminDetails::build)
                .orElseThrow(() -> new UsernameNotFoundException("账号或密码错误"));
    }
}